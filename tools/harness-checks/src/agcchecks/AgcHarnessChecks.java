package agcchecks;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import org.apache.log4j.Logger;

import java.util.List;

/**
 * Runs AGC checks in the refit simulator during an Exiled Sector harness run whose scenario contains "agcChecks".
 * Does nothing otherwise.
 */
public final class AgcHarnessChecks extends BaseEveryFrameCombatPlugin {

    static final Logger LOG = Global.getLogger(AgcHarnessChecks.class);
    static final String PREFIX = "[AGC-CHECK] ";
    private static Boolean enabled;
    private static boolean finished;
    private static String onlyCheck;

    private CombatEngineAPI engine;
    private List<Check> checks;
    private int index;
    private float checkTime;
    private float warmup;
    private int passed, failed, skipped;

    private static boolean enabled() {
        if (enabled == null) {
            enabled = false;
            boolean harness = System.getProperty("exiledsector.harness.save") != null || System.getProperty("exiledsector.harness.newGame") != null;
            if (harness) {
                try {
                    String scenario = Global.getSettings().readTextFileFromCommon("exiledsector_harness_scenario");
                    enabled = scenario != null && scenario.contains("\"agcChecks\"");
                    java.util.regex.Matcher only = java.util.regex.Pattern.compile("\"agcOnly\"\s*:\s*\"([^\"]*)\"").matcher(scenario == null ? "" : scenario);
                    if (only.find()) onlyCheck = only.group(1);
                } catch (Exception e) {
                    LOG.info(PREFIX + "could not read the harness scenario: " + e);
                }
            }
        }
        return enabled;
    }

    @Override
    public void init(CombatEngineAPI engine) {
        this.engine = engine;
    }

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        if (finished || engine == null || !engine.isSimulation() || !enabled() || engine.isPaused() || engine.getPlayerShip() == null) return;
        warmup += amount;
        if (warmup < 3f) return;
        if (checks == null) {
            checks = Checks.all(engine);
            if (onlyCheck != null) checks = checks.stream().filter(c -> c.name.equals(onlyCheck)).toList();
            LOG.info(PREFIX + "START " + checks.size() + " checks");
        }
        Check check = checks.get(index);
        checkTime += amount;
        Check.Result result;
        try {
            result = check.tick(checkTime, amount);
        } catch (Throwable error) {
            LOG.info(PREFIX + check.name + " threw", error);
            result = Check.Result.fail("threw " + error);
        }
        if (result == null && checkTime > check.timeout) result = Check.Result.fail("timed out after " + check.timeout + " s; " + check.progress);
        if (result == null) return;
        switch (result.verdict()) {
            case "PASS" -> passed++;
            case "FAIL" -> failed++;
            default -> skipped++;
        }
        LOG.info(PREFIX + result.verdict() + " " + check.name + ": " + result.detail());
        try {
            check.cleanup();
        } catch (Throwable error) {
            LOG.info(PREFIX + check.name + " cleanup threw", error);
        }
        index++;
        checkTime = 0f;
        if (index >= checks.size()) {
            finished = true;
            LOG.info(PREFIX + "DONE " + passed + " passed, " + failed + " failed, " + skipped + " skipped");
        }
    }
}
