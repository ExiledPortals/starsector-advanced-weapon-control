# Advanced Weapon Control

## Code style
- No comments in code I write or change. Make the code say it through names and small functions. Leave existing comments in code I don't touch.
- Names are human readable: full words, no abbreviations or single letters (apart from a short lambda parameter or loop index). A name says what the thing is or does.
- Write code to meet SonarQube's default quality and complexity rules:
  - Keep cognitive complexity per function at or under 15 (`kotlin:S3776`). Split long or deeply nested functions and prefer early returns.
  - No unused code, imports, parameters or private members, and no duplicated blocks.
  - Keep functions, classes and parameter lists small.

## Conventions
- Player-facing text (button labels, tooltips, notices) is as short as it can be while still saying what happens. When in doubt, cut it.
  - Don't add a bracketed reminder of what a term covers.
  - Don't name or repeat what is already on screen, such as the ship, weapon or tag the player is looking at.
  - State the rule, not the mechanism behind it: "can't be used while X", not an explanation of why.
  - Describe the outcome rather than listing every case when the cases don't help the player decide.
- Line endings: git stores LF and checks files out as CRLF (`core.autocrlf=true`); that's expected, don't report or convert it. Only mixed endings within one file matter. Edit keeps endings; `sed -i` and scripts splitting on `\n` don't, so write scripted edits back with the file's existing ending.
