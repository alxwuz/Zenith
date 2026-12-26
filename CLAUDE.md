# Zenith
Android app that blocks apps and tracks screen time (Kotlin, Compose).

## Talking to me
- Very simple English and short sentences. Say honestly what wasn't checked.
- Say the plan in one or two sentences, then post short updates.

## Releases
- Merging a pull request into master releases a new version. One APK, no store version.
- Bug fixes: release when all checks pass, then tell me it's out.
- Features and design changes: wait for my yes.
- Big blocking or design changes: first give me a test APK and 2 or 3 things to try.

## Work
- Test what you changed once. Run all tests once before pushing.
- Blocking changes are risky, so check those as much as needed.
- Fix clear bugs you find on the way. List other ideas at the end.
- Every bug fix gets a test, if one can catch it.
- Every blocking feature uses the check in OverlayActionHandler. Never add a second one.
- For design work, looking good matters more than the smallest change. Look at screenshots before you finish.

## Subagents
- Use subagents regularly, without asking first. Use Sonnet 5.6 (`model: "sonnet"`) with high effort (`effort: "high"`).
- Good jobs for them: searching, reviewing changes, checking for leftovers, research, and parts that don't depend on each other. Run them at the same time.
- Two agents never edit the same files. Check what they report before using it.
- After a blocking change, let one review it for ways an app stays open or a block screen shows at the wrong time.
