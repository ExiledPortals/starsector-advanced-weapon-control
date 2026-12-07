package com.dp.advancedgunnerycontrol.utils

import com.fs.starfarer.api.Global
import java.lang.RuntimeException
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType


class AdvancedGunneryControlLogClass

// will randomly throw exceptions when set to true
const val TEST_MODE = false

/**
 * Handles to the java.lang.reflect methods these helpers use. Mod code can't name those classes (the game's script
 * loader refuses them), so they're reached through method handles, built once on first use.
 */
private class ReflectAccess {
    private val methodClass = Class.forName("java.lang.reflect.Method", false, Class::class.java.classLoader)
    private val fieldClass = Class.forName("java.lang.reflect.Field", false, Class::class.java.classLoader)
    private val lookup = MethodHandles.lookup()
    val methodName: MethodHandle = lookup.findVirtual(methodClass, "getName", MethodType.methodType(String::class.java))
    val methodReturnType: MethodHandle = lookup.findVirtual(methodClass, "getReturnType", MethodType.methodType(Class::class.java))
    val methodInvoke: MethodHandle = lookup.findVirtual(methodClass, "invoke", MethodType.methodType(Any::class.java, Any::class.java, Array<Any>::class.java))
    val fieldGet: MethodHandle = lookup.findVirtual(fieldClass, "get", MethodType.methodType(Any::class.java, Any::class.java))
    val fieldName: MethodHandle = lookup.findVirtual(fieldClass, "getName", MethodType.methodType(String::class.java))
    val fieldType: MethodHandle = lookup.findVirtual(fieldClass, "getType", MethodType.methodType(Class::class.java))
    val fieldSetAccessible: MethodHandle = lookup.findVirtual(fieldClass, "setAccessible", MethodType.methodType(Void.TYPE, Boolean::class.javaPrimitiveType))
}

// A failed build is retried on the next use, and that use logs the failure as before.
private val reflect by lazy { ReflectAccess() }

// What a class declares never changes, so the lookups below are done once per class and name. The refit screen runs
// about ten of them every frame. Only successful lookups are kept; a failure is retried and logged on every call.
private data class MemberKey(val type: Class<*>, val name: String, val declared: Boolean = false)

private val methodsByName = HashMap<MemberKey, List<Any>>()
private val methodNamesByClass = HashMap<Class<*>, List<String?>>()
private val methodsByReturnType = HashMap<MemberKey, Any>()
private val fieldsByName = HashMap<MemberKey, List<Any>>()
private val fieldsByTypeName = HashMap<MemberKey, List<Any>>()

/** The class's fields (made accessible) for which [matches] holds, in declaration order. */
private fun accessibleFields(type: Class<*>, matches: (field: Any) -> Boolean): List<Any> {
    val fields: Array<out Any> = type.declaredFields
    return fields.filter {
        reflect.fieldSetAccessible.invoke(it, true)
        matches(it)
    }
}

/** The class's methods named [name], public ones (inherited too) or, if [declared], its own. In the order the JVM lists them. */
private fun methodsNamed(type: Class<*>, name: String, declared: Boolean): List<Any> =
    methodsByName.getOrPut(MemberKey(type, name, declared)) {
        val methods: Array<out Any> = if (declared) type.declaredMethods else type.methods
        methods.filter { reflect.methodName.invoke(it) == name }
    }

fun getFieldsByName(fieldName: String, instanceToGetFrom: Any, narrativeContext: String? = null): List<Any?> {
    try {
        throwOccasionally()
        val fields = fieldsByName.getOrPut(MemberKey(instanceToGetFrom.javaClass, fieldName)) {
            accessibleFields(instanceToGetFrom.javaClass) { reflect.fieldName.invoke(it).toString() == fieldName }
        }
        return fields.map { reflect.fieldGet.invoke(it, instanceToGetFrom) }
    }catch (e: Exception){
        Global.getLogger(AdvancedGunneryControlLogClass().javaClass).error(
            "Tried to get fields named $fieldName of object of type ${instanceToGetFrom.javaClass}." +
                    " Failed due to the following exception: $e"
        )
        narrativeContext?.let {
            Global.getLogger(AdvancedGunneryControlLogClass().javaClass).warn(
                "Provided context: $it"
            )
        }
        return emptyList()
    }
}

fun getFieldsByTypeName(typeNameContains: String, instanceToGetFrom: Any, narrativeContext: String? = null): List<Any?> {
    try {
        throwOccasionally()
        val fields = fieldsByTypeName.getOrPut(MemberKey(instanceToGetFrom.javaClass, typeNameContains)) {
            accessibleFields(instanceToGetFrom.javaClass) { reflect.fieldType.invoke(it).toString().contains(typeNameContains) }
        }
        return fields.map { reflect.fieldGet.invoke(it, instanceToGetFrom) }
    }catch (e: Exception){
        Global.getLogger(AdvancedGunneryControlLogClass().javaClass).error(
            "Tried to get fields of types that contain $typeNameContains of object of type ${instanceToGetFrom.javaClass}." +
                    " Failed due to the following exception: $e")
        narrativeContext?.let {
            Global.getLogger(AdvancedGunneryControlLogClass().javaClass).warn(
                "Provided context: $it"
            )
        }
        return emptyList()
    }
}

fun getMethodNames(instanceToGetFrom: Any, narrativeContext: String? = null): List<String?>{
    return try {
        throwOccasionally()
        methodNamesByClass.getOrPut(instanceToGetFrom.javaClass) {
            val methods: Array<out Any> = instanceToGetFrom.javaClass.getDeclaredMethods()
            methods.map { reflect.methodName.invoke(it) as? String }
        }
    }catch (e: Throwable){
        Global.getLogger(AdvancedGunneryControlLogClass().javaClass).error(
            "Tried to get method names of object of type ${instanceToGetFrom.javaClass}." +
                    " Failed due to the following exception: $e")
        narrativeContext?.let {
            Global.getLogger(AdvancedGunneryControlLogClass().javaClass).warn(
                "Provided context: $it"
            )
        }
        listOf()
    }
}

fun hasMethodNamed(instanceToGetFrom: Any, methodName: String, narrativeContext: String? = null): Boolean{
    return getMethodNames(instanceToGetFrom, narrativeContext).any {
        it == methodName
    }
}

/** Invokes the first method named [methodName] that accepts [arguments]; if every one throws, the last error is logged. */
fun invokeMethodByName(methodName: String, instance: Any, vararg arguments: Any?, declared: Boolean = false, narrativeContext: String? = null) : Any?
{
    try {
        throwOccasionally()

        var exception: Throwable? = null
        for (method in methodsNamed(instance::class.java, methodName, declared))
        {
            try {
                return reflect.methodInvoke.invoke(method, instance, arguments)
            }catch (e: Throwable) {
                exception = e
            }
        }

        exception?.let { throw it }

        throw NoSuchMethodError("The method to invoke could not be found")


    }catch (e: Throwable){
        Global.getLogger(AdvancedGunneryControlLogClass().javaClass).error(
            "Tried to invoke method named $methodName of object of type ${instance.javaClass} with arguments: $arguments." +
                    " Failed due to the following exception: $e")
        narrativeContext?.let {
            Global.getLogger(AdvancedGunneryControlLogClass().javaClass).warn(
                "Provided context: $it"
            )
        }
        return null
    }
}

/**
 * if multiple methods return this type, one will be evoked arbitrarily
 */
fun invokeMethodThatReturnsType(instance: Any, returnTypeNameContains: String, vararg arguments: Any?, narrativeContext: String? = null): Any?{
    try {
        throwOccasionally()

        val key = MemberKey(instance::class.java, returnTypeNameContains)
        val foundMethod = methodsByReturnType[key] ?: run {
            val methods: Array<out Any> = instance::class.java.declaredMethods
            // the last match, as before
            methods.lastOrNull { reflect.methodReturnType.invoke(it).toString().contains(returnTypeNameContains) }
                ?.also { methodsByReturnType[key] = it }
        }
        return reflect.methodInvoke.invoke(foundMethod, instance, arguments)
    }catch (e: Throwable){
        Global.getLogger(AdvancedGunneryControlLogClass().javaClass).error(
            "Tried to invoke a method that returns a type containing $returnTypeNameContains of object of type ${instance.javaClass} with arguments: $arguments." +
                    " Failed due to the following exception: $e")
        narrativeContext?.let {
            Global.getLogger(AdvancedGunneryControlLogClass().javaClass).warn(
                "Provided context: $it"
            )
        }
        return null
    }
}

fun throwOccasionally(){
    if(!TEST_MODE) return
    if(Math.random() < 0.05f) throw RuntimeException("This is a randomly thrown exception used for testing. This shouldn't happen in a release build.")
}
