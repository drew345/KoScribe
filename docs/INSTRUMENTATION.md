# Synthetic cross-app instrumentation smoke test

## Manual compatibility with floating Korean review

Use the signed editor on user 0 with SwiftKey selected. Preserve the installed
APKs first. Build the API-free version with
`./gradlew :app:assembleDebug :smoke:assembleDebug -PkoscribeStartupArm=REVIEW -PkoscribeManualCompatibilityFixture=true`.
Verify the installed service reports `Manual compatibility fixture: true`,
speech, translation and automatic insertion off, and no active draft.
It checks local microphone start/stop and passes fixed English through the
normal floating preview. A local worker supplies fixed Korean after 1.5 s.
This build restricts Insert to the same-signed test app and skips Ear saving.
The counter `Focus queries issued` should remain unchanged before
Translate and increase by one before Insert. The query discards the
reported node. Verify captures and writes remain unchanged until Insert.

Run each method of `com.koscribe.smoke.ManualPrecommitRecheckSmokeTest`
separately with the non-suppressing `com.koscribe.smoke/.KoScribeTestRunner`
and the single indicated readiness flag set to `true`.

| Method | Flag | Expected result |
| --- | --- | --- |
| `unchangedEditorStillConfirmsOnePreservingManualInsert` | `manualPrecommitControlReady` | Original middle cursor, one confirmed write, both sides preserved |
| `finalReadSwitchRefusesBeforeEitherEditorReceivesAWrite` | `manualPrecommitSwitchReady` | Another field takes focus during the final read, zero writes |
| `finalReadCaretMoveRefusesBeforeEitherEditorReceivesAWrite` | `manualPrecommitCaretReady` | Original cursor moves during the final read, zero writes |

Check the preview, keyboard, field, control and session receipts before proceeding.
An uncertain write ends that draft. Restore the helper and selected daily build
in place. The daily compatibility build adds `-PkoscribeManualCompatibility=true`
to the November 29 daily flags. The test-only flag must be absent.
An optional `CONTENT=DEFERRED` in an ordinary receipt means a generic window
update left the final field check in charge. Only that marker establishes
that the event rule ran on a phone.

## Triage manual Insert across editors

Start with the installed daily build and SwiftKey. Read the latest manual Insert receipt and commit counter before the test. Ask the user to choose an empty composer and run one normal Insert with a short fixed sample in their usual output mode. For EN, use one line. Have the user leave the draft unsent and report whether the words appeared and whether the panel closed. Record only the fresh `MANUAL_INSERT_V1` receipt and the change in the commit counter. Both are available in **Advanced & diagnostics** or from the exact KoScribe service dump. Keep chat content out of the test record.

| What the receipt shows | What to compare next |
| --- | --- |
| No fresh receipt | Check whether the workflow reached the result panel and its Insert control. |
| `RESULT_NOT_SINGLE_LINE` or `RESULT_TOO_LONG_OR_UNSAFE` | Check the prepared result against the ordinary writer's one-line and 512 UTF-16 code unit limits. If a short sample passes, compare it with the format and length of the reported failure. |
| `COMMIT=NO` and initial focus or session unavailable | Compare the untouched return from review with one deliberate tap in the same composer. The Instagram comment check below illustrates the comparison. |
| `COMMIT=NO` and a metadata, caret or final-read failure | Reproduce that specific difference in the signed editor. Compare a stable destination with a genuine field switch, caret move or selection at the check in question. |
| `COMMIT=REQUESTED` and `OUTCOME=UNCERTAIN` | End the write trial. Use the user's observation and the first postcommit failure to design the matching read-only or signed-editor comparison. |
| `OUTCOME=CONFIRMED` | Verify the phrase appeared once at the intended cursor. Record the composer and setup that passed. |

For a change that applies across apps, name the editor behavior and the evidence that still ties the active input session and caret to the intended field. Verify one preserving write in the stable fixture and zero writes when the field or caret changes before commit. For a confirmation change, also verify that a stale read from a displaced field stays uncertain after the single write request. Use another editor that exposes the same behavior to measure how broadly the change applies.

## Focused empty fields with a missing node input type

Build both signed apps with
`./gradlew :app:assembleDebug :smoke:assembleDebug -PkoscribeStartupArm=REVIEW -PkoscribeKarrotReviewedInsert=FIXTURE -PkoscribeFocusedEmptyFixture=true`.
Check for `Focused empty fixture: true`, `MODE=FIXTURE` and
`SCOPE=SIGNED_FIXTURE`. Run one method of
`com.koscribe.smoke.RelativeEmptyInsertSmokeTest` at a time with
`com.koscribe.smoke/.KoScribeTestRunner` and its sole readiness flag set
to `true`. The test uses a fixed Korean edit and two lookalike fields.

| Method | Readiness flag | Required result |
| --- | --- | --- |
| `reviewedStableEditedResultInsertsOnce` | `reviewedStableReady` | One confirmed write in the original editor |
| `reviewedLookalikeSwitchBeforeCommitWritesNothing` | `reviewedPrecommitSwitchReady` | Neither editor receives a write |
| `reviewedLookalikeSwitchDuringExactPostreadStaysUncertain` | `reviewedPostreadSwitchReady` | One original write, zero alternate writes, terminal uncertainty |

Use `-e focusedEmpty RELATIVE` for offset `-1` or `-e focusedEmpty ABSOLUTE`
for offset `0`. Both present an input-focused `TYPE_NULL` node with the
editable flag off. `EDITABLE_RELATIVE` and `EDITABLE_ABSOLUTE` turn that
flag on. Verify the reported origin, `ROUTE=FOCUSED_EMPTY`, read counts
and terminal outcome. The current signed test selects its editor before
recording and checks for the restored input, one discarded focus query
after the saved edit, and no pre-Insert reads, captures or writes. Only
the focused test variant waits 600 ms for keyboard restoration. Restore
the original helper and working app before
external testing. Real-app checks require their own authorization.

## Gmail empty body, writes disabled

Use `-PkoscribeRelativeEmptyReplay=true -PkoscribeKarrotReadOnlyDecision=true -PkoscribeReadOnlyDecisionTarget=GMAIL`
alone. Keep a verified signed restore of the working build. After an
approved in-place install, check `--gmail-read-only-decision-status` on
the exact KoScribe service for an idle observer with zero requests.

Wait for Andrew to choose a new untouched blank body in Gmail with SwiftKey
visible and confirm readiness. Send the DUMP-protected
`com.koscribe.prototype.GMAIL_READ_ONLY_DECISION_ONCE` broadcast to
KoScribe once, then use only the status command. The terminal receipt
reports the focused node's input type category, focus and editable flags,
and whether those observations agreed across checks. It separately reports
the input session, caret, binding and up to two one-character-per-side
samples as fixed codes. A timeout or interruption ends the check. Restore
and verify the working build, SwiftKey and Ear Test grant afterward.
The revised Gmail observer checks the second focused node again after
refresh. It defers generic content events to the existing session and
focus checks. The first, first changed and last observations report only
fixed flag categories. A later identity mismatch is terminal even when
earlier metadata matched. An absolute zero pair carries the historical
observer label `OBSERVED_NO_PROOF`. Check the two actual read codes.

## ChatGPT empty composer, writes disabled

Use `-PkoscribeRelativeEmptyReplay=true -PkoscribeKarrotReadOnlyDecision=true -PkoscribeReadOnlyDecisionTarget=CHATGPT` on the isolated diagnostic branch. Verify the daily restore and use a signed in-place build with the installed Ear Test provider and authority. Check the probe's idle receipt with `--chatgpt-read-only-decision-status` on the exact KoScribe service.

After the user has chosen a freshly opened, untouched empty composer with SwiftKey visible and confirmed readiness, send the DUMP-protected `com.koscribe.prototype.CHATGPT_READ_ONLY_DECISION_ONCE` broadcast to KoScribe once. Save the terminal status. Two returned samples can distinguish absolute zero from relative local zero when the input binding stays stable. Initial cursor evidence, a current-session callback and an interruption have different meanings. Keep the experimental APK installed between checks until Andrew asks for the daily build. After restoration, verify the daily hash, SwiftKey and the existing Ear Test read grant.

## Fixed EN empty-composer writer checks

Build with `-PkoscribeStartupArm=REVIEW -PkoscribeKarrotReviewedInsert=EN_FIXTURE` and the matching signed smoke helper. With the phone unlocked and SwiftKey selected, run each `com.koscribe.smoke.RelativeEmptyInsertSmokeTest` method separately through `.KoScribeTestRunner` with its sole readiness argument set to `true`.

| Method | Readiness argument | Required result |
| --- | --- | --- |
| `enReviewedStableEnglishInsertsOnce` | `enReviewedStableReady` | The original empty field receives the exact English once and the panel closes. |
| `enReviewedLookalikeSwitchBeforeCommitWritesNothing` | `enReviewedPrecommitSwitchReady` | Switching fields during the final precommit read leaves both fields unchanged with zero writes. |
| `enReviewedLookalikeSwitchDuringExactPostreadStaysUncertain` | `enReviewedPostreadSwitchReady` | The original field receives one write, the alternate receives zero, and the stale exact read leaves the result uncertain. |

After these pass, `-PkoscribeStartupArm=REVIEW -PkoscribeKarrotReviewedInsert=CHATGPT_EN` enables one explicit Insert of the disclosed fixed sample into a fresh, verified empty ChatGPT composer. SwiftKey stays selected. Have Andrew tap Insert once and leave the draft unsent. Compare his observation with `--karrot-reviewed-insert-status` and stop after the first outcome.

## Spoken EN in a fresh ChatGPT composer

Build with `-PkoscribeStartupArm=REVIEW -PkoscribeSpeech=true -PkoscribeTranslation=false -PkoscribeKarrotReviewedInsert=CHATGPT_SPEECH`. Use the signed Ear-enabled runtime on the A35. The spoken mode uses the same verified empty-field writer and its own persistent one-use allowance. Verify the APK, SwiftKey, idle service, zero write requests and the Ear Test grant before the trial.

Andrew opens a fresh empty ChatGPT composer and uses KoScribe's EN mode to dictate a short single-line sentence of his choice. He reviews or edits the transcript, confirms English, taps Insert once, and leaves it unsent. Collect the code-only receipt and his observation of whether it appeared once. Keep the transcript and chat out of the test record. Leave the experimental APK installed unless Andrew requests the daily build.

## Instagram DM and post-comment review return, writes disabled

Use the isolated debug configuration `-PkoscribeStartupArm=REVIEW -PkoscribeInstagramReviewNoWrite=true`. The observer uses the real English review screen and its Confirm English action with a fixed sample. Each surface is identified by the user's choice. Keep SwiftKey selected. Check the installed daily APK and prepare its verified restore before installing the observer in place.

1. Ask the user to focus an already-empty Instagram DM with SwiftKey visible. After confirmation, request `--instagram-observe-dm-arm` through the KoScribe service dump. The arm samples the baseline and opens KoScribe review. Have the user tap **Confirm English** and leave the Instagram field untouched.
2. Save the code-only `--instagram-observe-status` receipt after `SETTLED`. Compare the baseline with the review Activity stop callback and the delayed return sample. Clear the observer's own result with `--instagram-observe-clear` and verify `IDLE` before changing surfaces.
3. Repeat with `--instagram-observe-comment-arm` in an already-empty top-level comment composer under a post. After saving the untouched return receipt, ask for one tap in the same field. Request `--instagram-observe-refocus-check` once and save the result. Record missing field identity or a changed destination explicitly.
4. Verify the actual destination capture and write request counters, clear the diagnostic and restore the daily APK in place. These observations cover initial field recognition. Successful recognition alone does not establish full precommit or postcommit behavior.

## Paired postcommit node-identity check in the signed editor

Use the verified signed relative-insert writer from the November 20 signed-editor test (`identity-writer-signed.apk`, SHA-256 `8BDD9496086A2B77862661FAAA7A2B6AA5214CB2B9DEED06C770FBAA039E4EDA`). Build and sign `:smoke:assembleDebug` from the paired fixture. Verify both signing identities, the helper payload and the daily restore APK before installing in place on the A35 with SwiftKey selected.

Run each `com.koscribe.smoke.RelativeEmptyInsertSmokeTest` method separately through `.KoScribeTestRunner`. Each receives only its listed readiness argument besides the method selector.

| Method | Readiness argument | Intended change after one Insert |
| --- | --- | --- |
| `sameServedEditorChangesFocusedNodeAfterOneInsert` | `relativeInsertNodeDriftReady=true` | The same served editor supplies a different focused accessibility node. |
| `lookalikeFieldTakesFocusAfterOneInsert` | `relativeInsertLookalikeReady=true` | A second real field with matching presentation takes focus. |

Compare the fixture's independent recipient, focus, text, caret and connection observations with KoScribe's first failed check and terminal state. An earlier guard, or missing independent evidence, leaves the node-identity comparison inconclusive. End each case after its single action, retain the code-only receipts, restore the daily APK and remove the signed helper.

## Postcommit field identity in the signed editor

Build the secure REVIEW writer with `-PkoscribeStartupArm=REVIEW -PkoscribeRelativeEmptyInsert=true` and the signed smoke helper. Run `RelativeEmptyInsertSmokeTest#appliedCommitWithPostcommitClassDriftStaysTerminal` with the sole readiness argument `relativeInsertPostcommitMetadataReady=true`. The real Karrot trial flag stays off.

The receiver applies one ordinary text commit, then changes the accessibility class reported by the same focused editor. Compare the receiver's exact saved text, caret and commit counts with the first identity check the writer reports as failed. Only record a diagnostic match when the named property agrees with the independently observed receiver change. Record an earlier failure separately. Restore the daily APK and verify SwiftKey and helper removal.

## One manual, unsent Karrot DM trial

Build the debug app with `-PkoscribeStartupArm=REVIEW -PkoscribeKarrotManualTrial=true`. The trial uses the fixed text **테스트 문구입니다.** (“This is a test phrase”). Prepare the signed APK and the verified daily restore. Check the A35, user 0, selected SwiftKey, installed daily hash and idle service. Install in place and check the trial's code-only IDLE status before asking Andrew to open a conversation.

1. Andrew opens a Karrot DM of his choice and taps its already-empty message field to bring up SwiftKey. If it contains a draft, he can choose another conversation. Leave the field untouched and wait for his readiness reply.
2. Arm once with the package-targeted, DUMP-protected broadcast `com.koscribe.prototype.KARROT_MANUAL_TRIAL_ARM`. This consumes the trial before the app shows its panel. Arming binds the focused field and input session. Only Andrew's tap on **Insert once** can request the write.
3. Andrew taps **Insert once** once, leaves the message unsent, and reports whether the exact phrase appeared once. Record that observation independently of KoScribe's terminal state, reason, confirmation source and commit-call count. A refusal or uncertain result ends the trial. Use the code-only status or log tag `KoScribeKarrotTrial` for passive verification.
4. For the diagnostic trial, save the terminal receipt before restoring the daily APK. Read `POSTCOMMIT_FIRST_SITE`, `POSTCOMMIT_FIRST_REASON`, `POSTCOMMIT_FIRST_EVENT` and `POSTCOMMIT_FIRST_MS` alongside `POSTREAD_POLL`, `POSTREAD_IPC` and `POSTREAD_MAIN`. These describe what KoScribe observed through the end of the attempt. Keep the two trials' receipts in separate directories.
5. Restore the daily APK in place, verify its digest and idle service, and check that SwiftKey remains selected. Leave the draft under Andrew's control.

## Real Karrot DM with writes disabled

Build the debug app with both `-PkoscribeRelativeEmptyReplay=true` and
`-PkoscribeKarrotReadOnlyDecision=true`. Verify the signed APK and daily
restore before updating in place. Check the one-shot observer is installed
and idle before inviting Andrew to choose a conversation. He opens a fresh
DM with a blank composer and taps the field so SwiftKey appears. If the
conversation has a draft, he should choose another DM. Wait for his signal
before issuing the one observation.

Use the package-targeted, DUMP-protected
`com.koscribe.prototype.KARROT_READ_ONLY_DECISION_ONCE` broadcast. Save
only its code-only receipt. Observe the focused Karrot field, its input
session, and at most two styled surrounding-text requests of one character
on either side. Separate absolute cursor evidence from the selection
*within* the returned sample. A result with offset -1 has no absolute
offset of its own. Stop on lost continuity, refusal or timeout. Use the
status command for passive recovery. Restore the daily app and verify it.

## ChatGPT empty-composer decision with writes disabled (candidate, November 29)

The same one-shot observer can target the Android ChatGPT composer only in an
explicit isolated debug build:
`-PkoscribeRelativeEmptyReplay=true -PkoscribeKarrotReadOnlyDecision=true -PkoscribeReadOnlyDecisionTarget=CHATGPT`.
Keep startup OFF and all speech, translation, automatic/manual writer, visual,
comparison and other probe flags false. The target defaults to Karrot for the
historical invocation; release fixes the target to OFF. This is a read-only
measurement, not a compatibility change or insertion permission.

The DUMP-protected action is
`com.koscribe.prototype.CHATGPT_READ_ONLY_DECISION_ONCE`; passive service status
uses `--chatgpt-read-only-decision-status`. Arm only once in a newly opened,
untouched empty composer after SwiftKey is selected and the user confirms
readiness. The observer checks the exact `com.openai.chatgpt` input package,
one focused app window/root/node, current input generation and zero-caret
evidence. It makes at most two styled `getSurroundingText(1, 1, ...)` calls,
rejects and discards nonempty results without logging text, and stops on a
changed input, event, screen state, or three-second deadline. Record only the
code-only terminal receipt and read/commit counts. A `WOULD_RESERVE` receipt
describes this read-only policy comparison; it never grants the ordinary writer
an insertion permit. A refused or interrupted observation is inconclusive.
Preserve the installed daily APK and restore it after the scoped measurement.

## One guarded manual Insert in a fresh empty field

Use the signed Android 17 REVIEW writer and the signed smoke helper. Select
only `RelativeEmptyInsertSmokeTest#freshUntouchedEmptyAfterEditedKoreanInsertsOnce`
with `-e relativeInsertFreshReady true`. The helper saves a fixed edited
Korean draft in KoScribe, focuses the newly constructed signed destination
and checks its initial caret. It leaves the destination text and selection
alone during setup. One action on the result panel's Insert control consumes
the trial.

Compare the destination's independent evidence (draft, final caret, applied
commit count and unchanged source) with KoScribe's transaction counts and
confirmation. Record which event confirmed the write. The historical
November 6 check specifically observed a selection event without a later
keyboard callback. Keep that observation separate when reporting a manual
insert confirmed by a keyboard callback. Restore the verified daily APK
and remove the helper after collecting the outcome.

## Untouched empty field decision with writes disabled

Use the masked `WisprProbeActivity` from the signed fixture and the debug
KoScribe observer built with `-PkoscribeRelativeEmptyReplay=true`. Start
from a newly constructed field, leave it empty and keep SwiftKey selected.
The baseline for comparison is the November 19 cleared-field trace, rows
17–19. Reuse that trace without typing and clearing the fixture again.

Check the fixture's private status before and after the observation. Require
the same new session, masked mode, foreground window, field focus, visible
SwiftKey, served editor, zero length and a complete trace without an edit.
The ready marker includes the original zero caret. The product reports its
own selection evidence, reads and reservation independently.

Once the fixture is ready, use this one-shot request from the Android shell:

```shell
adb shell am broadcast --user 0 --receiver-foreground -a com.koscribe.prototype.RELATIVE_EMPTY_DECISION_ONCE -p com.koscribe.prototype
```

Read the terminal `RELATIVE_EMPTY_DECISION_V1` line from the
`KoScribeDecision` log tag for this observer process. `WOULD_RESERVE` means
the relative capture, bounded reads and precommit policy passed for the
focused signed editor. The diagnostic ends there with writes disabled.
Record a refusal at its stated stage or a failed measurement separately.
This trial omits the result-panel host, saved draft and dispatch.

## Wispr insertion in the owned editor

The debug smoke APK contains a standalone editor for one spoken phrase,
“The blue lantern is ready.” Install the signed smoke helper and leave the
daily KoScribe APK in place. Open the test editor with
`adb shell am start --user 0 -W -n com.koscribe.smoke/.WisprProbeActivity`.
The initial field reproduces the incomplete accessibility metadata and
relative surrounding-text response used by the Karrot fixture. Record the
field mode. An ordinary field is available if the Wispr bubble cannot target
the masked one.

Verify readiness from `adb shell run-as com.koscribe.smoke cat files/wispr-probe-status.txt`
before asking Andrew to dictate. Andrew uses the Wispr bubble and stops
dictation normally. Leave the resulting draft in the field during collection.
Read the same session's phrase category and ordered editor callbacks.
Nested operations can belong to one insertion. A received input-connection
commit establishes the route into this field. Caller identity and behavior
inside Karrot require separate evidence. Remove the helper after saving the
code-only result.

## November 20 single tap after a blocked clear

The waiting baseline is row 17 (zero-caret callback), row 18 (text change),
and row 19 (matching accessibility selection) in the
[November 19 comparison](DEVICE_TESTS.md#november-19--cleared-field-compared-with-a-genuine-later-edit).
The change was still unresolved 3.111 seconds after clear.

On the signed no-write comparison build, run the isolated method
`com.koscribe.smoke.RelativeEmptyInsertSmokeTest#callbackClearedSingleTouchNoWriteReplay`
with the sole readiness argument `-e relativeEmptyTapReady true`. The runner
is `com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner` in user 0.
Confirm the late notification left the same empty field blocked before
dispatching the single tap. Record the handled touch and the service's
input-method callback receipt against the same uptime clock. Compare the
field, input session, selection and reported composition. An accessibility
selection event alone cannot establish a new input-method callback.
[Android InputMethod.onUpdateSelection](https://developer.android.com/reference/android/accessibilityservice/InputMethod#onUpdateSelection(int,%20int,%20int,%20int,%20int,%20int))

The authorized tap was delivered. The post-tap status request failed and the
callback outcome remains inconclusive. The retained log contains the touch
boundary. [November 20 device result](DEVICE_TESTS.md#november-20--one-tap-in-the-blocked-empty-field).

## Android 17 cleared field and later edit comparison

The signed test editor supplies the
ground truth about its own edits. KoScribe sees the callbacks, notifications
and bounded read from the served editor. It classifies the returned state
without receiving the fixture's expected result.

Use both `-PkoscribeRelativeEmptyReplay=true` and
`-PkoscribeRelativeEmptyCompare=true`. Run only
`com.koscribe.smoke.RelativeEmptyInsertSmokeTest#callbackClearedNoWriteComparison`
with the single readiness argument `-e relativeEmptyCompareReady true`.
The user 0 runner is
`com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner`. The fixture arms
the comparison only after the masked target has focus. Ordinary replay status
continues to work without arming a read.

Read the four `COMPARE_PHASE` records and the paired `COMPARE_OUTCOME`
alongside the JUnit result. A missing status header permits at most two
additional passive status requests. A duplicate, incomplete trace or
changed session still fails the run. Restore the verified daily APK and
remove the helper after testing.
[Completed comparison](DEVICE_TESTS.md#november-19--cleared-field-compared-with-a-genuine-later-edit).

Compare an empty field after the original clear with a genuine subsequent
edit which leaves a character in the field and the cursor at zero. Record
which deliveries actually occurred after the clear callback, whether KoScribe
could read the same target, and whether any intervening activity made the
sample ambiguous. A genuine edit followed by a clear before sampling can
also yield an empty result. A successful state comparison by itself says
nothing conclusive about the origin of an individual notification.

Android documents that the read can return null, may return less text than
requested, and leaves the editor and selection intact.
[AccessibilityInputConnection.getSurroundingText](https://developer.android.com/reference/android/accessibilityservice/InputMethod.AccessibilityInputConnection#getSurroundingText(int,%20int,%20int))

## Android 17 cleared-field notification replay (November 19)

Use the separate debug replay build with `-PkoscribeRelativeEmptyReplay=true`
and the ordinary startup arm OFF. The test helper and app must share the
installed KoScribe signing identity. Install the helper first, then update
KoScribe in place. The helper supplies the fixed sample, selects it and clears
its own masked editor. SwiftKey remains selected. KoScribe observes delivered
input callbacks and accessibility notifications, with Insert disabled.

Run the single `com.koscribe.smoke.RelativeEmptyInsertSmokeTest#callbackClearedNoWriteReplay`
method with `-e relativeEmptyReplayReady true` and the
`com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner` runner in user 0.
Read both the replay classification and the JUnit result. A clean run can
collect usable evidence without reproducing the blocker.

Compare the trace immediately before clear with the zero-caret callback and
the later samples in that same input session. Identify the first notification
that changed unresolved from false to true after the callback. An event while
already unresolved can keep that state, and a later accepted callback can
clear it. A clean replay is a distinct result. A session change or missing
callbacks limits what can be attributed to the clear. Package-scoped events
identify the test app. They cannot by themselves identify the exact emitting
view. The Android event timestamp describes when the event was sent.
[AccessibilityEvent.getEventTime](https://developer.android.com/reference/android/view/accessibility/AccessibilityEvent#getEventTime())

Restore the November 17 live APK in place, verify its installed hash and
normal service settings, and remove only the test helper after the replay.
This observation is independent of the five insertion acceptance cases below.
The third A35 replay reproduced the blocker.
[Recorded sequence and results](DEVICE_TESTS.md#november-19--android-17-cleared-field-notification-replay).

## Android 17 empty-composer experiment (November 19)

Use the test artifacts identified in PROGRESS for `codex/karrot-android17`.
The product build enables secure REVIEW and only `koscribeRelativeEmptyInsert`.
It accepts only the same-signed `com.koscribe.smoke` editor. It uses fixed
review text and the existing manual Insert action. The installed daily app is
the November 17 Android 17 correction. The restore APK is
`correction-live-review-verified-signer.apk` with SHA-256
`A6B10E5F9FDABD0AE8B9C4F07820367048CB2F28A9D0639B7B5E3C47E192F23B`
in the insertion-regression worktree's `app/build/insertion-regression-20261117/`.

Once Andrew confirms the phone is plugged in, unlocked and available, verify
the installed product matches that restore, SwiftKey is selected and KoScribe
is idle. Update in place with the matching signer and install the matching
test helper for user 0. Keep the live credential and app data intact.

Run the five pending methods individually, in this order. Each takes one
readiness argument set to `true`. The class prefix is
`com.koscribe.smoke.RelativeEmptyInsertSmokeTest#` and the runner is
`com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner`.

| Method | Sole readiness argument | Expected result |
| --- | --- | --- |
| `hiddenSelectedSuffixCannotConfirmApparentExactRelativeRead` | `relativeInsertHiddenSuffixReady` | The fixture appends and selects an extra character. One write, terminal uncertainty, saved result retained. |
| `callbackClearedEmptyInsertsOnce` | `relativeInsertClearedReady` | After typing and clearing the target, one confirmed insertion of the saved Korean at the expected caret. |
| `selectedRangeWithNullSelectedTextRefusesBeforeCommit` | `relativeInsertSelectedReady` | Existing selection survives. Zero writes. |
| `firstReadOrdinaryTargetChangeRefusesBeforeCommit` | `relativeInsertChangedReadReady` | The target changes after the first read. Both fields are preserved. Zero writes. |
| `acknowledgedWithoutVisibleChangeIsTerminalOneAttempt` | `relativeInsertUncertainReady` | Fixture acknowledges one request and applies zero. Terminal uncertainty and result retained. |

The revised November 19 helper passed the first case and stopped at the
second case's cleared-field setup, before Insert. Read the
[device record](DEVICE_TESTS.md#november-19--android-17-hidden-selected-suffix)
for that run. On November 20 all three remaining cases passed using newly
constructed signed fixtures. The changed-field check samples the exact preview
and usable Cancel in the same window for up to two seconds after refusal.
The cleared-field case remains blocked before Insert. [Device record](DEVICE_TESTS.md#november-20--selection-and-between-read-change).

Read the method's result, counters and fixed outcome code before advancing.
Stop at the first failure or interruption. At the end restore the verified
November 17 live APK in place, verify its installed hash and normal flags,
check SwiftKey and service state, and remove only the test helper.
The historical sixth method `freshUntouchedEmptyAfterEditedKoreanInsertsOnce`
passed on November 6 and in a freshly constructed Android 17 editor on November 20. These five checks use only the owned editor.

## Automatic approval-to-insertion candidate — November4

Use the reviewed secure API-free REVIEW build with AUTO_INSERT=true. Speech,
translation, visual and Karrot probe flags must be false. Eligibility remains
`com.koscribe.smoke` only. Run while Andrew has confirmed the phone is free;
one exact method and its sole flag at a time. Never run the entire instrumented
suite. Inspect each outcome before continuing and restore the saved regular
speech/translation APK afterward. No screenshots or external app inspection.

Method prefix: `com.koscribe.smoke.AutomaticInsertSmokeTest#`.

| Method | Sole flag |
| --- | --- |
| `unchangedEmptyOriginalAutoInsertsOnceAndDismisses` | `autoEmptyReady` |
| `unchangedMiddleOriginalPreservesBothSides` | `autoMiddleReady` |
| `changedOriginalFallsBackAndLateRestoreNeedsManualInsert` | `autoChangedReady` |
| `changedOriginalCaretFallsBackWithoutLateAutoRetry` | `autoCaretReady` |
| `changedOriginalFieldFallsBackWithoutWritingEitherField` | `autoFieldReady` |
| `initialSelectedRangeRequiresManualFallbackWithoutWriting` | `autoSelectedReady` |
| `reviewCancelNeverAutoCommits` | `autoCancelReady` |
| `acceptedButUnobservedAutoCommitIsTerminalWithoutInsertRetry` | `autoUncertainReady` |

Pass the flag with value `true` to the existing
`com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner`. Automatic success
requires one confirmed commit, exact fixture text, SwiftKey retained, collapsed
Ko visible, no result controls and zero increment in `Auto manual result renders`.
Changed destination cases must fall back before writing. The uncertain fixture
accepts a single commit call without applying it; the draft must remain terminal
with no Insert retry. A sample pass is not proof of live translation processing
or external-app automatic eligibility; those are separate acceptance gates.

The retained-host harness additionally waits for the service's full retained
review proof before normal automatic Confirm. Policy REVIEW alone proves the
input/focus phase, not settled keyboard geometry. The ineligible selected-range
case still follows its manual fallback path. The Cancel-only lifecycle diagnostic
waits at most two seconds for full retained review proof or terminal fallback,
reports READY/FALLBACK/TIMEOUT, then Cancels without Confirm or a write. This
observational wait does not extend the app's entry deadline. A harness pass alone
is not hypothesis acceptance: inspect readiness, refusal and no-write counters.

## Existing instrumentation architecture

The dedicated `:smoke` debug APK targets its **own** package, `com.koscribe.smoke`. Android restarts an instrumentation target process; self-targeting prevents the test command from restarting KoScribe's accessibility service. The smoke APK has no launcher, runtime permission, credential, or product code. AndroidX Test currently merges a normal `REORDER_TASKS` permission and test helper activities into its APK. Its one nonexported fixture Activity contains a standard EditText and no Send control. This creates a synthetic cross-app destination in a separate process from KoScribe. Do not use the earlier app-targeted AndroidTest command: on the A35 it stopped the service before any test action.

Precondition: exactly one authorized physical A35 in user 0, with KoScribe accessibility and microphone permission already enabled; SwiftKey remains selected. The synthetic suite does not change permissions, accessibility settings, the keyboard, or any messaging app. It never sends a message or presses Enter. Product button selectors inspect only `com.koscribe.prototype` nodes; the editor selector inspects only the stable `local_test_editor` in `com.koscribe.smoke`. It finds unique enabled product buttons by exact label and uses `ACTION_SHOW_ON_SCREEN` for clipped own controls. `ACTION_SET_TEXT` and `ACTION_SET_SELECTION` prepare only the synthetic smoke editor; production insertion still uses its guarded accessibility input connection.

The custom runner forces `FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES` in both `getUiAutomation` overloads, and every test acquisition supplies it explicitly. That flag prevents UI Automation from suppressing installed accessibility services. The tests do not use UiDevice or a no-flag UiAutomation connection.

Build with the shared JDK/SDK environment in `docs/PHASE1.md`:

```powershell
.\gradlew.bat :app:assembleDebug :smoke:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

With the device and user confirmed, keep the already-installed product APK if its build is unchanged; install only the smoke APK. Run each normal case separately so its diagnostic trace is captured before another fixture starts:

```powershell
adb -d install --user 0 -r smoke/build/outputs/apk/debug/smoke-debug.apk
adb -d shell am instrument --user 0 -w -e class com.koscribe.smoke.LocalEditorSmokeTest#emptyEditorEnglishInsertsExactlyOnce com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
adb -d shell am instrument --user 0 -w -e class com.koscribe.smoke.LocalEditorSmokeTest#middleCaretPreservesTextOnBothSides com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
adb -d shell am instrument --user 0 -w -e class com.koscribe.smoke.LocalEditorSmokeTest#cancelAfterStopPreservesExistingDraft com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
adb -d shell am instrument --user 0 -w -e class com.koscribe.smoke.LocalEditorSmokeTest#selectedRangeRefusesRecordingAndPreservesDraft com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
adb -d shell am instrument --user 0 -w -e class com.koscribe.smoke.LocalEditorSmokeTest#leavingReviewCancelsWithoutInsertion com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
adb -d shell am instrument --user 0 -w -e class com.koscribe.smoke.LocalEditorSmokeTest#editedEnglishReviewPreservesMiddleFixtureText com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
adb -d shell am instrument --user 0 -w -e class com.koscribe.smoke.LocalEditorSmokeTest#politeSamplePreservesKoreanEmojiDraftAroundCaret com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
adb -d shell am instrument --user 0 -w -e class com.koscribe.smoke.LocalEditorSmokeTest#casualSampleInsertsIntoEmptyEditor com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

The three main cases require the smoke editor and its window focused with an IME window visible immediately before opening the bubble. They leave recording open for two seconds and wait 750 ms after review appears before confirming or cancelling. They check empty-field EN insertion, cancellation after Stop, and insertion at a middle caret in existing synthetic text. A fourth, explicitly diagnostic empty-field case first verifies that the smoke editor/window is focused and an IME window is present, then issues one global Back to hide that IME. It waits for the IME window to disappear and the smoke editor to remain focused before running the same EN flow. It never reads the keyboard tree or text. A pass in this keyboard-hidden case alone is **not** acceptance of the normal keyboard-visible flow. Each wait is bounded. Failure cleanup clicks the exact KoScribe Cancel control when available, or brings the smoke fixture forward so the recording Activity's normal `onPause` releases the microphone. Results contain test names and fixed reason codes, never field text or UI dumps. If setup reports `BUBBLE_NOT_AVAILABLE`, check the exact KoScribe accessibility component state before retrying; an enabled setting alone does not prove the service is bound. A pass covers this synthetic cross-app editor only. Real messaging-app compatibility and Phase 1 acceptance remain separate gates.

On failure the suite requests `dumpsys activity service` for the exact KoScribe component and prints only its bounded fixed diagnostic codes; it does not emit the raw dump or editor text.

The keyboard-hidden isolation method is `com.koscribe.smoke.LocalEditorSmokeTest#emptyEditorKeyboardHiddenDiagnostic`. Run it separately by substituting that value after `-e class`; the ordinary visible-keyboard method remains the primary feasibility check. An unfiltered class invocation runs all nine methods, including the one global Back diagnostic.

The selected-range negative verifies refusal before recording and exact draft preservation. The interrupted-review negative brings only the existing synthetic fixture forward with `REORDER_TO_FRONT`, verifies cancellation, and checks that its draft remains unchanged after the insertion delay. Cancellation drafts end in a space to avoid testing active-word composition instead of cancellation.

The edited-English case finds one visible enabled EditText within the single focused KoScribe application window, verifies the review controls and fixed sample, and changes only that review field with `ACTION_SET_TEXT`. It requires the IME to be visible and verifies exact insertion between both original fixture sides. This tests edited-content return with SwiftKey visible; it does not establish real SwiftKey keystroke/composition behavior. That remains a separate manual/device check.

The Korean cases exercise exact 요/반말 choices with their fixed samples. The polite case preserves both Korean and emoji around a UTF-16 middle caret; the casual case starts empty. These verify insertion and mode routing, not speech recognition or translation. The fixture keeps the screen on only while its own window is visible; it never changes the global timeout, wakes the phone, or unlocks it.

## Separately gated KakaoTalk self-chat tests

`KakaoExternalDraftSmokeTest` is separate from the synthetic class and skips by default. Its two flags are mutually exclusive: `externalDraftReady` applies only to the completed unsent fixed-sample trial, and `externalRecordCancelReady` applies only to recording/Cancel diagnostics. Each method independently checks its own flag before any product action. Never run the unfiltered external class with either flag; select the exact method. Andrew subsequently authorized continued scoped recording/Stop/Cancel diagnostics without insertion or sending. That ongoing authorization covers repeats within the same scope; it does not authorize another confirmation/insertion trial.

The authorized no-insertion method is `com.koscribe.smoke.KakaoExternalDraftSmokeTest#kakaoEmptyComposerPoliteRecordCancelPreservesEmptyDraft`. Verify live empty self-chat and SwiftKey preconditions; the exact single-method command is:

```powershell
adb -d shell am instrument --user 0 -w -e class 'com.koscribe.smoke.KakaoExternalDraftSmokeTest#kakaoEmptyComposerPoliteRecordCancelPreservesEmptyDraft' -e externalRecordCancelReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

The method verifies the sole focused KakaoTalk application window and only its focused input node, an empty/hint composer with the approved narrow empty-caret rule, and the exact selected and visible SwiftKey IME. It requires no preexisting Stop/Cancel, opens KoScribe's bubble, chooses 요, waits for a fresh visible Stop, records for about two seconds, then taps Stop and **Cancel**. It never taps confirmation or Copy. It checks the same original field remains empty immediately and after 1.2 seconds, with SwiftKey still selected and visible. No chat tree, other field, keyboard tree, screenshot, Send, Enter, editor action, app launch, setting, or permission is touched. Failure cleanup can tap only KoScribe's exact Cancel control. The fixed reason codes never include the draft contents.

After KakaoTalk regains focus, the no-insertion test allows up to four seconds for SwiftKey to become visible before checking the empty field. This accommodates asynchronous keyboard return; it does not retry recording or insertion.

KoScribe's first-content diagnostic fields describe the latest successful editor capture and persist after Cancel. If an external test fails before mode selection, do not attribute retained diagnostic fields to that failed preflight.

The lifecycle timing diagnostic also retains six one-shot own-UI milestones:
collapsed bubble `addView` return, panel launch request, accepted panel bind,
resume callback, focus callback with a known own-window ID, and a focused own
window accepted by the existing modal gate. It prints only each milestone's
BEFORE/AFTER difference from capture completion and the first valid content
event occurrence, never raw timestamps or IDs. Add return is not proof that a
frame rendered; a callback is not proof of accepted guard state. The separate
verified-window milestone reuses the existing guard observation. Missing
milestones remain NOT_OBSERVED; invalid/missing event times remain UNKNOWN.
No cross-app query or insertion policy is added by these diagnostics.

## Startup isolation experiment (authorized 2026-10-23)

Andrew authorized separating the bubble and recording-panel startup steps.
The controlled design uses compile-time debug opt-in arms and the same existing
Ko / 요 controls; extra runtime test controls would change the overlay geometry.
The normal build remains the default. The experiment arms are:

| Arm | After the original field capture | Observation scope |
| --- | --- | --- |
| HOLD | Keep the expanded bubble, do not launch a panel | Bounded 1.5-second baseline |
| COLLAPSE | Collapse the bubble normally, do not launch a panel | Bounded 1.5-second collapse observation |
| PANEL | Launch the recording panel immediately, keep the expanded bubble | Recording / Stop / Cancel only |

Each experiment must use the original capture and existing invalidation rules;
it must never recapture or restore an invalidated session. Experimental builds
block insertion and clipboard recovery in the service and omit confirmation
controls. A timeout must end the probe and release any microphone use. The
external test verifies the expected build arm before acting, requires a fresh
probe start, and checks the same original empty focused field plus SwiftKey
after cleanup. Existing privacy limits and the closed earlier insertion trial
still apply. The preserved ordinary APK is restored after measurements.

Only events during each active probe count toward its comparison. In particular,
the final cleanup rerenders the bubble after the observation ends.
Absence of a first-content record after an earlier invalidation does not mean
there were no content events. Build hashes, measured outcomes, and limitations
belong in `DEVICE_TESTS.md` after execution.

Build with `-PkoscribeStartupArm=HOLD`, `COLLAPSE`, or `PANEL` and keep each
APK under a distinct ignored build-output filename. Omitting the property uses
OFF; release builds always use OFF. The test checks the installed arm from
KoScribe's fixed-code dump and requires its capture count to advance exactly
once, so a retained earlier result cannot satisfy a new run.

Use only one exact method in
`com.koscribe.smoke.KakaoStartupIsolationSmokeTest` with its corresponding
argument; never run the whole class/suite or combine legacy external flags.

| Exact method suffix after `#` | Required argument |
| --- | --- |
| `captureOnlyHoldsExpandedBubbleWithoutPanel` | `-e startupHoldReady true` |
| `collapseOnlyHoldsWithoutPanel` | `-e startupCollapseReady true` |
| `panelOnlyStartsWithoutCollapsingBubble` | `-e startupPanelReady true` |

For example, after installing the verified HOLD APK and confirming the live
empty self-chat/SwiftKey preconditions:

```powershell
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.KakaoStartupIsolationSmokeTest#captureOnlyHoldsExpandedBubbleWithoutPanel' -e startupHoldReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

The initial comparison has no extra settling delay between opening Ko and
selecting 요. HOLD therefore isolates the absence of later collapse/launch,
but cannot distinguish capture/mode-tap effects from delayed effects of opening
the expanded bubble. Add a matched settling condition only if the observations
make it useful. A refused panel startup is not a completed recording/Stop/Cancel
flow, even when the final preservation assertions succeed.

## Nonfocusable startup candidate (authorized 2026-10-23)

The debug-only OVERLAY build replaces Activity startup with recording controls
inside the already-expanded nonfocusable bubble window. It keeps that window's
attachment, token, position, flags, and measured viewport; only its own child
controls change during the active session. No window add/remove/update is part
of recording startup. The same original target is captured once;
it must remain focused and identifiable throughout. Visibility is required
before and after the panel; the panel intentionally covers part of the screen.
Missing/changed/ambiguous
target, content/selection/input transitions, lock, and ownership loss cancel
terminally and stop the microphone. The modal Activity gate is not used as an
overlay exception. OFF/default/release keeps the ordinary editable Activity.

This bounded candidate displays the selected mode, recording status, Stop,
and Cancel. Stop requires positive reads and its own non-null recorder
configuration reporting unsilenced capture, then releases the microphone and
shows readonly fixed English with Cancel. It does not demonstrate speech
recognition, editable review, translation, or insertion. These recording-only
experiment arms hard-block insertion and clipboard recovery; the later REVIEW
arm has its own separate synthetic gates below. The compact window does not cover
the whole screen; external target/focus/input changes retain terminal refusal.
An eight-second cancellation deadline ends the session. Cleanup
exceptions are reported as uncertain, block new capture, and trigger bounded
release retries; the deadline is not proof of microphone release.

Build with `-PkoscribeStartupArm=OVERLAY :app:assembleDebug` and preserve the
verified APK/hash separately under ignored build output. Use only one exact
method in `com.koscribe.smoke.KakaoOverlayRecordingSmokeTest`, with the sole
`-e overlayReady true` flag. Never combine it with older external/startup flags
or run an unfiltered class/suite. Both methods verify the installed OVERLAY arm,
fresh capture, same original empty focused Kakao field and selected/visible
SwiftKey during recording and immediately/1.2 seconds after cleanup:

```powershell
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.KakaoOverlayRecordingSmokeTest#nonfocusableOverlayRecordsStopsAndCancelsWithoutDraftMutation' -e overlayReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.KakaoOverlayRecordingSmokeTest#nonfocusableOverlayCancelDuringRecordingReleasesOwnerAndPreservesDraft' -e overlayReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

Run separately and inspect each result before proceeding. Root operates the
phone; implementation/review agents do not. Inspect only focused-field/root
metadata, IME identity, own controls, and bounded fixed-code diagnostics. Check
the exact app's RECORD_AUDIO AppOps after each run to establish capture ended.
No confirmation, Copy, insertion, Send, Enter, chat traversal, screenshot,
permission change, or automatic target recapture is authorized by these tests.
Record exact installed APK, measured result, and limitations in DEVICE_TESTS.

The OVERLAY first-child-window diagnostic privately snapshots at most 16 direct
child windows at capture and first target CHILDREN event, using IDs/types only.
It exports fixed add/remove/retain/type/order counts and exact own-host matches;
incomplete data remains unknown. It never retrieves child roots, titles, or
view trees. IDs clear at session end. Both snapshots are delivery-time data and
cannot prove event cause or harmlessness. The refusal remains unconditional.

The first CHILDREN event also records relative occurrence/delivery timing to
capture start/completion, own Stop entry, and
REVIEW_CHILDREN_POPULATED_CALLBACK. That last callback follows microphone
release and construction of the readonly review controls; it is not evidence
that review remained visible. Zero/negative/future event timestamps are UNKNOWN.
Only signed relative deltas leave the process. Timing adds no external reads
and does not filter, defer, or exempt any event.

## Independent recording, Stage 1

Andrew chose review first, then tap the intended field and Insert. The debug
RESELECT arm starts a separate recording session with no destination capture.
It returns before accessibility target handling and passive editor callbacks.
Own host stability, microphone proof, screen-off/lock, interruption, destruction,
and a 15-second session deadline still govern cleanup. RESELECT blocks commit
and Copy; REVIEW has separate synthetic gates below. Default/release remains OFF
until replacement gates pass.

Stage 1 provides recording -> Stop -> readonly fixed English review -> Cancel.
It does not implement editable review, translation, destination selection, or
insertion. Build with `-PkoscribeStartupArm=RESELECT`; preserve the verified APK
separately before resetting ordinary build output to OFF.

After Andrew prepares the empty Kakao self-chat and visible SwiftKey, run only:

```powershell
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.KakaoReselectRecordingSmokeTest#unboundRecordingOverThreeSecondsStopsReviewsAndCancels' -e reselectReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

The sole opt-in flag is mutually exclusive with all older external test flags.
The smoke checks zero product destination captures, a fresh own-microphone proof,
recording surviving 3.2 seconds after that proof, Stop/review/Cancel, ended cleanup,
and the same empty focused field/visible SwiftKey during and after the flow.
Only the smoke reads the external focused editor; it never mutates that editor.
Counters supplement source review rather than proving absence of every possible
editor read. Check exact-app RECORD_AUDIO AppOps after execution. Never use a
whole suite, Copy, confirmation, Send/Enter, chat traversal, or screenshot here.

The planned later destination check needs its own fresh transaction and full
event/input guards; the Stage 1 unconditional RESELECT callback exits must be
replaced with phase-aware handling before that check can exist.

## Editable English review synthetic checks (2026-10-24)

Use the separately built and reviewed `-PkoscribeStartupArm=REVIEW` candidate,
not the earlier RESELECT recording-only candidate. Run only exact methods in
`ReviewFlowSmokeTest`, one at a time, with their sole matching flag:

| Method | Sole flag |
| --- | --- |
| `editedEnglishCopyClosesAndReappearsAfterImeCycle` | `reviewCopyReady` |
| `editedEnglishInsertsIntoEmptyFixtureOnce` | `reviewInsertEmptyReady` |
| `longEnglishInsertsAtMiddlePreservingKoreanAndEmoji` | `reviewInsertMiddleReady` |
| `fixedKoreanSampleInsertsIntoEmptyFixture` | `reviewKoreanReady` |
| `selectedRangeRefusesAndPreservesResult` | `reviewSelectionReady` |
| `koreanEditRejectsThenCancelPreservesFixture` | `reviewKoreanEditReady` |
| `acknowledgedButUnchangedCommitIsTerminallyUncertain` | `reviewUncertainReady` |
| `exactComposedCommitConfirmsAndDismissesOnce` | `reviewComposedExactReady` |
| `wrongComposedCommitStaysTerminallyUncertain` | `reviewComposedMismatchReady` |
| `editedEnglishEmptyInsertReportsNaturalConfirmationOrTerminalProbe` | `reviewConfirmationProbeReady` |

```powershell
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.ReviewFlowSmokeTest#editedEnglishCopyClosesAndReappearsAfterImeCycle' -e reviewCopyReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

These tests launch and mutate only our synthetic fixture and KoScribe's review
editor, with SwiftKey selected/visible. They never open or inspect a conversation,
invoke Send/Enter, or change keyboard selection. Copy replaces the clipboard
with a fixed synthetic result; do not read or restore earlier clipboard content.
The Copy test checks our clip metadata before examining the known synthetic text.
The uncertainty fixture acknowledges both commit overloads without changing
text, exercising terminal uncertainty and the absence of another Insert action.
Earlier Oct24 runs ended on WINDOW_OR_FOCUS_CHANGED. The composed-confirmation
candidate later reached POSTCONTEXT_UNCONFIRMED after unchanged observations;
check the actual terminal code each time.
REVIEW launches omit the unused protected editor and opt out of autofill. The
default fixture still includes that editor for explicit protected-field tests.

Tests check zero destination captures/commits during recording and review, then
fresh capture only after explicit Insert. Exact text/one-commit counters and
bubble dismissal are assertions, not conclusions from a void API return. English
edits use the owned review EditText's accessibility action; this verifies editable
content handling with the keyboard visible, not actual SwiftKey keystrokes or
prediction. Those still require a manual device check. No real translation runs.
The Korean-edit Cancel test may reveal its exact own Cancel node with one
ACTION_SHOW_ON_SCREEN. Bounded polling remains on that original node/window;
no generic scroll, Back, or coordinates. Closure requires draft NONE, unchanged
capture/commit counters, and absent review controls regardless of visibility.

Inspect each result before continuing. Root operates ADB; coding/review agents
do not. Read only exact app AppOps, fixed service codes, own nodes, and keyboard
metadata. Keep all older real-app tests outside this run; never execute a whole
class/suite. The actual phone results belong in DEVICE_TESTS and PROGRESS.

Startup prerequisite: awake/unlocked does not exclude an open notification shade.
On Oct24 the fixture attached/resumed/drew normally but the shade held focus;
UiAutomation exposed only two SYSTEM windows. A fixed-category WindowManager
focus check identified the shade; closing it resolved startup without changing
product guards or timeout. Never read notification contents to diagnose this.
Fixture publication follows setContentView; never query hasWindowFocus off the
main thread during construction. Startup timeout diagnostics contain only own
lifecycle counters, window-type counts, package classifications, and flag bits.

The new composed tests enable two extra synthetic editors only for their exact
opt-in flags. Each delegates one commit and leaves a framework composing span
on the resulting text. One uses the requested result; the other substitutes a
fixed incorrect synthetic result. Both require POSTCOMMIT_COMPOSING_OBSERVED
after the current commit, so losing the span before observation fails branch
proof. Exact requires confirmation/dismissal and stable text; mismatch requires
COMPOSED_POSTCONTEXT_UNCONFIRMED, no Insert or editing recovery, preserved result,
one product/fixture commit, and Cancel cleanup. Default/manual fixtures are unchanged.

The following probe instructions describe the previous secure980E diagnostic.
That bounded round is closed. The approved postcommit rule now admits composed
observations and removed the old ORIG composition-rejection record; use the new
deterministic methods for acceptance, not a rerun of the old probe.

The confirmation probe is a diagnostic, not an insertion acceptance test. Use its
sole flag with that exact method. It makes one synthetic empty-field commit and
handles natural CONFIRMED separately from terminal UNCERTAIN. The latter path
prints only bounded POST_DIAG or POST_COMPOSE codes before cleanup, verifies no
retry/rearm/success relabeling, then Cancels while preserving the expected fixture
text. Outcomes distinguish natural confirmation, complete diagnostics, a complete
but nonproving composition observation, and incomplete ABORT. None of the
diagnostic outcomes is an insertion acceptance pass. Run at most two fresh
attempts for the Oct24 composition investigation; no automatic retry.

The probe exists only in debug REVIEW for the synthetic package, after
NODE_CARET_MISMATCH or ACTIVE_COMPOSITION has already ended eligibility. CARET
retains original/T0/T1/DONE; COMPOSITION has ORIG plus T0/T1/T2/DONE, targeted at
immediate/150ms/500ms after probe start. A 750ms check refuses delayed-sample
admission; Android IPC can still take longer. The ORIG composition record uses
the existing observation: I=complete same-target/host identity, CX=expected
context+offset, CK=expected connection caret, NK=expected node caret, NA=node/
connection agreement. Span metadata reports presence, count capped at16, first
start/end, zero-length flag, more-than-cap and unavailable/error flags; never
span objects, text, or hashes. Later same-field observations cannot rehabilitate
the transaction or prove uninterrupted insertion continuity.

## Manual SwiftKey review gate (2026-10-24)

This Insert procedure passed on secure980E4299... after clarified instructions.
It covers one actual SwiftKey edit and guarded insertion in the synthetic field.
The earlier Oct24 visual checkpoint stopped after dragging/selecting, without
Insert, and is over.

The debug smoke APK has a launcher named **KoScribe test editor**. Its exported
DebugFixtureLauncherActivity ignores caller data/extras/actions and constructs
only a fixed manual-mode intent to the existing nonexported SmokeEditorActivity.
The manual mode has one ordinary field under "Test message" with a hint, no
prefilled text, and no protected/uncertain editors. Automated default and REVIEW
fixture modes retain their respective fields. It never types, focuses a message
field, records, copies, or inserts.
Root can open it without changing the product APK:

```powershell
adb -d shell am start --user 0 -W -n com.koscribe.smoke/.DebugFixtureLauncherActivity
```

Andrew verifies the single manual fixture field is empty, taps it, then Ko -> EN ->
Stop after about two seconds. In the review he taps the END of the fixed sample,
types ` Please wait.` using actual SwiftKey keys, taps Confirm English, returns
to that destination field, and taps Insert once. Scroll inside the own review
if its Confirm control is below the viewport. Leaving review before confirming
cancels it. Recording has a 15-second deadline; review/result has three minutes
from review creation, not renewed by edits. No automatic retries on uncertainty.

Make the location explicit: after confirmation the small Ko bubble becomes the
result box. Its top row is EN/Move and Cancel; the bottom row is Insert and Copy
& close. Insert is in that floating box, not Android's cursor Paste/Autofill menu.
If the row is missing, pause for a report rather than substituting Paste. Manual
Paste can use a sample left by a prior Copy test; it does not use KoScribe's
current result unless Copy was explicitly pressed.

Record his exact behavioral report separately from code evidence. Success needs
the expected edited sentence and bubble dismissal plus own state CONFIRMED,
draft NONE, captures/commits each +1, and ended microphone use. This gate is
accepted only when those observations agree. They agreed on Oct24, as recorded
in DEVICE_TESTS. This does not establish all composition or prediction cases.
Only fixed synthetic content is used.

### Restored-focus variant (manual synthetic PASS 2026-10-24)

Start a fresh empty manual fixture after confirming the previous draft ended.
Andrew taps it before opening Ko, records/stops, edits the fixed English with
SwiftKey and confirms. After returning, he must not tap the destination field.
If the cursor is visibly restored in the intended field, he taps floating Insert
once. Otherwise stop and record absent restored focus. No Paste/Copy, retap to
force focus, or retry. Confirm his report against one capture/commit delta,
CONFIRMED, draftNONE, dismissal and ended microphone use. Keep all product checks;
the implementation already captures afresh on Insert without a recent-tap token.
Andrew's report and own state agreed on secure980E4299... / smoke9D3F9563...:
one new capture/commit, CONFIRMED, draftNONE, dismissal, microphone ended3.415s.
This accepts the tested empty fixture, not automatic focus restoration in all apps.

For subsequent authorized Kakao diagnostics on REVIEW, use the manual recording
-> Stop -> Cancel-in-review flow and require zero capture/commit delta. Do not
run KakaoReselectRecordingSmokeTest on REVIEW: it requires the RESELECT build.
Keep focused-field privacy limits and the closed real-app insertion scope.

## Review-surface comparison (2026-11-05)

This is an API-free, hard no-write diagnostic. Build the product separately with
`-PkoscribeStartupArm=REVIEW -PkoscribeReviewSurfaceProbe=ACTIVITY` and `OVERLAY`.
Other experiment flags must be false; ordinary/release default to OFF. Save both
APKs and their generated BuildConfig, plus the matching smoke APK, after source
review. Preserve the secure installed MVP for restoration; never clear its data.
The six November5 invocations completed; measurements and limitations are in
[DEVICE_TESTS](DEVICE_TESTS.md#review-surface-comparison-2026-11-05).

Both arms use fixed English, the same original-target observer and an unchanged
collapsed bubble host. The Activity arm uses the existing ReviewActivity/theme
through an isolated branch; it is not the November4 recording/global-ledger
candidate. During review, the current input connection belongs to the review:
original text/caret remain UNKNOWN. Read the original bounded context only after
the owned target's input session, window, root and node agree again. The probe
has no insertion permit, draft, microphone, API or clipboard path.

After a fresh phone-readiness reply, install the reviewed matching arm and run
one exact method with its sole readiness flag. Do not invoke the whole suite.
All methods belong to `com.koscribe.smoke.ReviewSurfaceComparisonSmokeTest`:

| Method | Sole flag | Human action |
| --- | --- | --- |
| `activityMiddleCaret` | `activityMiddleReady` | Append ` test` with SwiftKey, then tap Dismiss probe |
| `overlayMiddleCaret` | `overlayMiddleReady` | Append ` test` with SwiftKey, then tap Dismiss probe |
| `activityIdenticalAlternate` | `activityAlternateReady` | None |
| `overlayIdenticalAlternate` | `overlayAlternateReady` | None |
| `activitySameViewRebind` | `activityRebindReady` | None |
| `overlaySameViewRebind` | `overlayRebindReady` | None |

Example for the first case:

```powershell
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.ReviewSurfaceComparisonSmokeTest#activityMiddleCaret' -e activityMiddleReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

The positive cases wait for actual user typing and user-controlled dismissal;
never simulate typing with ACTION_SET_TEXT or automatically dismiss on the first
keystroke. The four negatives mutate only the owned fixture, then dismiss. Both
fields contain identical fixed text/caret. Same-view rebinding changes only a
private fixture epoch, without an artificial input restart; the app cannot read
that oracle. Observer MATCH with oracle CHANGED exposes an indistinguishable
logical destination, not automatic eligibility or a failed test harness.

Record per-arm target-root/node availability while the review owns focus,
input-session changes, returned identity/caret/context, oracle agreement and
cleanup. First-null role describes this probe's bounded inventory sample; it
cannot identify the historical missing root. JUnit completion means the diagnostic
ran, not that its observed comparison passed. `microphone=NEVER_STARTED` is not
a recording-cleanup result. Require zero destination-capture/commit/automatic-
attempt/recording-proof counters and unchanged SwiftKey. No screenshots, external
editor actions or Send. Stop on interruption or unexpected effects and inspect
the result before continuing. Restore the saved secure MVP when the session ends.

## Manual Korean result review (2026-11-05)

Use secure manual REVIEW with its fixed Korean sample. Speech, translation,
auto insertion, visual mode and all probes must be off. The existing recording
path briefly checks microphone availability and then stops. Tests use fixed
English and Korean, make no API requests and never press Copy or Send.

Run one `com.koscribe.smoke.ManualResultEditSmokeTest` method at a time in the
owned fixture, with its single flag set to `true`. Inspect the JUnit result,
destination/commit deltas, microphone stop and cleanup before proceeding.

| Case | Method | Flag |
| --- | --- | --- |
| Discard a Korean correction, retain original, cancel with zero writes | `discardKeepsPreparedKoreanWithoutWriting` | `manualResultDiscardReady` |
| Read a long result and reach its actions above SwiftKey | `longKoreanPreviewCanBeReadAndControlsReached` | `manualResultLongReady` |
| Explicit Insert uses the prepared Korean unchanged | `uneditedPreparedKoreanIsVisibleAndInsertsOnce` | `manualResultUneditedReady` |
| Save corrected Korean, choose a different fixture field, Insert at its middle caret | `editedKoreanInsertsOnlyFinalResultIntoChosenField` | `manualResultEditedReady` |

Done returns to the nonfocusable result panel. Check the full saved text there
before choosing a destination. For the long-layout case, first allow the
keyboard to return naturally. If necessary, select the known fixture field to
open SwiftKey, then require the preview and keyboard together before scrolling.
Record how the keyboard returned. For the Insert cases, require the chosen
cursor and keyboard before the explicit Insert.

The tests edit only KoScribe's own result editor. Only the final manual Insert
may open a destination transaction. The expected target string includes the
original prefix and suffix. The source field must stay intact. Verify the Copy
payload in source/unit checks without replacing the user's clipboard.

## Stable-editor automatic sample (2026-11-05)

Deferred after the move to manual Korean result review.

This is a separate **write-capable**, API-free debug candidate. The six-case
review-surface comparison above remains hard no-write. Build the new arm with
`-PkoscribeStartupArm=REVIEW -PkoscribeStableOverlayAuto=true`; old AUTO, review
surface probe, visual, speech, translation and the other probes must remain off.
Save its signed APK, matching BuildConfig and exact smoke before any phone test.
The synthetic editor's stable logical backing is a test contract, not evidence
that a third-party composer has that property.

After final source review, successful builds, and fresh phone availability, use
only `com.koscribe.smoke.StableOverlayAutoSmokeTest`, one method and its sole
readiness flag. Inspect each result before proceeding. The tests open fixed
English directly and exercise one explicit sample approval or Cancel; they do
not record, translate through an API, type into a real app, use the clipboard,
press Enter or Send. A refusal or uncertain write is not a confirmed insertion.

| Order | Method | Sole flag | Required evidence |
| ---: | --- | --- | --- |
| 1 | `changedIdenticalFieldFallsBackBeforeWrite` | `stableAlternateReady` | Armed before change; target-specific refusal, zero commits, explicit manual recovery |
| 2 | `unchangedMiddleCaretInsertsOnce` | `stableMiddleReady` | One approval/confirmed commit; exact Korean/emoji prefix, suffix and caret; no manual result panel |
| 3 | `unchangedEmptyInsertsOnce` | `stableEmptyReady` | One approval/confirmed commit in empty stable editor |
| 4 | `reviewCancelNeverWrites` | `stableCancelReady` | Original and alternate untouched; clean Cancel |
| 5 | `changedCaretFallsBackBeforeWrite` | `stableCaretReady` | Cursor contradiction refuses before writing; restoring old position cannot rearm |
| 6 | `changedContextFallsBackBeforeWrite` | `stableContextReady` | Text contradiction refuses before writing; restoring old content cannot rearm |

The November 5 sample C passed case 1. Case 2 matched the original editor
twice but stopped at the transaction guard with zero commit requests. The
subsequent diagnostic D identified six window events, including a system window
added. Automatic testing is now deferred.
Keep each positive case's exact field contents, caret, single commit,
confirmation, zero intermediate result panels and clean completion as its
success criteria. A reason code on a failed test is evidence about that
failure. [Device record](DEVICE_TESTS.md#system-managed-swiftkey-and-first-guarded-return-on-november-5)

Compare an event's framework timestamp to the fresh editor read and transaction
creation using uptime. Android stamps accessibility events when dispatching
them. A timestamp preceding capture can identify a queued notification. It
alone cannot establish when an editor changed or make a write eligible.
[Android 16 app event dispatch](https://github.com/aosp-mirror/platform_frameworks_base/blob/android16-release/core/java/android/view/accessibility/AccessibilityManager.java#L657-L666)
and [system event dispatch](https://github.com/aosp-mirror/platform_frameworks_base/blob/android16-release/services/accessibility/java/com/android/server/accessibility/AccessibilityManagerService.java#L4387-L4393).

For example, the first (negative) gate is:

```powershell
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.StableOverlayAutoSmokeTest#changedIdenticalFieldFallsBackBeforeWrite' -e stableAlternateReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

Restore and verify the saved secure MVP after the session. Do not advance to a
positive write because a negative test happened to refuse for an unrelated
reason. Do not retry an ambiguous commit or claim this sample is a translation.

## Authorized save-prompt dismissal (2026-10-24)

Andrew explicitly authorized clicking the visible save prompt's negative action.
The separate helper must be run as its exact method with its sole flag:

```powershell
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.AutofillSaveDismissSmokeTest#dismissVisibleAndroidAutofillSaveNoOnce' -e autofillSaveNoReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

It launches no Activity and changes no focus. It queries only Android SYSTEM
roots for android:id/autofill_save_no, requires a unique visible enabled clickable
negative button with an allowed dismiss-only label, refreshes/rechecks the same
node, and clicks at most once. It rejects Never. No credential/vault reads,
generic dialog navigation, Back, coordinates, or provider/global settings.
NOT_FOUND means no click. CLICK_ACCEPTED means action acceptance, not independent
proof of dialog dismissal. Oct24's one invocation returned NOT_FOUND in 0.038s.
Do not use this as an automatic retry loop or run it with other test flags.

## Contextual bubble synthetic checks (2026-10-24)

Use a reviewed RESELECT build with `BubbleLifecycleSmokeTest`. These tests launch
only the synthetic fixture, read/traverse only KoScribe and fixture nodes, and
use window metadata for IME presence. They do not insert, copy, send, change
keyboard selection, or open a conversation. The idle test drags only the
observed Ko control. Its protected field contains no actual credential.

Run one exact method at a time, with its sole flag:

| Method suffix after `com.koscribe.smoke.BubbleLifecycleSmokeTest#` | Sole flag |
| --- | --- |
| `idleBubbleTracksImeHideCycleDragAndProtectedField` | `-e bubbleIdleReady true` |
| `savedPositionRestoresAfterProductServiceRestart` | `-e bubbleRestoreReady true` |
| `draggedHostStaysPinnedThroughSyntheticStopAndCancel` | `-e bubbleMicReady true` |

Example:

```powershell
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.BubbleLifecycleSmokeTest#idleBubbleTracksImeHideCycleDragAndProtectedField' -e bubbleIdleReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

The idle gate checks keyboard show/hide, explicit Hide suppression, a confirmed
IME hide/show rearm, physical drag without accidental expansion, position after
reopening, and hiding for a password-type fixture. It saves only its observed
coordinates in the smoke package's private test preferences. After that pass,
root may reinstall the exact same product APK without clearing app data to
restart the service, verify reconnect, then run the restore-only method. Do not
reinstall or clear the smoke package's data between those two gates.

The mic regression drags/opens the host, records, toggles the fixture IME while
recording to check host continuity, then Stop/review/Cancel. Check exact-app
RECORD_AUDIO AppOps afterward. Source review and this test do not prove general
orientation, multi-window, external display, or app compatibility. Hide tests
the suppression behavior; it does not establish Copy or insertion dismissal.

Run while Andrew is not using the phone; app switches can correctly invalidate a session. Instrumentation completion can remove the fixture and return to a previous real app. Do not take post-test full-screen screenshots on the assumption that the synthetic editor is still visible. Prefer exact fixture assertions and code-only traces; capture pixels only after independently verifying the current foreground is an owned synthetic screen.

References: [AOSP instrumentation target restart](https://source.android.com/docs/core/tests/development/instrumentation), [UiAutomation flag](https://developer.android.com/reference/android/app/UiAutomation#FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES), [flagged acquisition](https://developer.android.com/reference/android/app/Instrumentation#getUiAutomation(int)).

## Synthetic visual checkpoints (2026-10-24)

Andrew requested a way for the agent to see the same screen during the manual
experiment. Use discrete USB screenshots after he confirms a test step, not a
claim of continuous video observation. No scrcpy/mirror installation is required.
The current screenshot path uses binary-safe adb exec-out screencap transfer.
Verify the owned synthetic fixture is focused before AND after capture; discard
on mismatch. Review Activity snapshots also require the known synthetic origin.
Keep temporary images only in ignored app/build/visual-checks, remove after use,
and never commit screenshots or caller/notification details.

Ordinary REVIEW windows deliberately use FLAG_SECURE. Only an explicit local
`-PkoscribeStartupArm=REVIEW -PkoscribeVisualTest=true` debug build makes its own
review/overlay visible to screenshots; the review title and result handle say
VISUAL TEST. The property defaults false, rejects other startup arms when true,
and release hard-codes OFF/false. It does not alter insertion or microphone guards.
Synthetic-only usage is an operational boundary, not enforced by the build flag:
restore the separately saved secure REVIEW APK after the visual session and
before using any real app. Never change device-wide capture/privacy controls.

Save and identify separate secure and visual APKs before rebuilding ordinary
output as OFF/false. Check generated BuildConfig for each and the release variant.
During a visual session, ask Andrew to pause after one short sequence, inspect,
then continue. The draft's existing three-minute deadline still applies; no
ended draft is reused. Do not auto-poll screenshots while awaiting a reply:
foreground metadata alone does not exclude an incoming-call/notification overlay.
Stop visual work on an interruption and resume only when Andrew says ready.

## All-app insertion regression: owned metadata check (November 17)

Use branch `codex/insertion-regression`, based on accepted manual MVP9aee9cf.
This check can run against the unchanged live product APK with a separately
signed smoke APK. It does not click a product control or read editor text.
It focuses only a freshly created owned fixture, requests its keyboard, binds
root access to that fixture's known window ID, and emits fixed metadata bits
before/after one same-node refresh. It preserves accessibility services and
finishes the captured fixture in bounded cleanup. No mic/API/key/clipboard/
commit/Send action is performed. It is not an insertion acceptance test.

Build `:smoke:assembleDebug :smoke:lintDebug`, verify the current source and
artifact, then confirm exactly one authorized unlocked physical phone in user0,
SwiftKey selected and no active KoScribe draft/recording. Never run a whole suite.

```powershell
adb -d install --user 0 -r smoke/build/outputs/apk/debug/smoke-debug.apk
adb -d shell am instrument --user 0 -w -r -e class 'com.koscribe.smoke.OwnedFocusedMetadataSmokeTest#focusedFixtureNodeBeforeAndAfterRefresh' -e ownedFocusedMetadataReady true com.koscribe.smoke/com.koscribe.smoke.KoScribeTestRunner
```

Both the exact method and sole opt-in are enforced. Interpret the reported
`koscribe_owned_focused_metadata` code, not JUnit OK alone. Missing fixture focus
or ownership is a failed precondition; do not claim a metadata comparison ran.
The final independently reviewed harness SHA-256 is
`74B32D4697AA8B5CB716E7A029B6D698DA05BD49E46ED32A2A7D08F816AFE20A`;
local APK is `289588E3C57510F1AEDBF592C69D80EF63EB553A0B95E8375BB4FA489E0B4B1A`.
It subsequently passed on the phone in1.478s. Rebuilding/signing elsewhere may change the
APK hash; record and inspect that build rather than assuming byte identity.

The initial diagnostics-only service source SHA-256 was
`A2E5E767A0875D41435F7F4641622993D1BB9895BF64C4C94D6A9FD026F29269`.
It adds `Last editor mismatch` with fixed stage/bit details at the existing
refusal points. All insertion guards and result recovery remain unchanged.
Before any product update, verify the signer against the installed certificate
recorded in PROGRESS and preserve the accepted live APK for restoration.
The local `diagnostic-review-api-free-unmatched-signer.apk` (ACF25A4F) is not
installable over the product; never uninstall or clear product data to bypass
that mismatch. A correctly signed candidate needs secure REVIEW, speech/
translation/auto/visual/all other experiments false and review surface probe OFF.

The later Android17 correction is documented in RESEARCH and DEVICE_TESTS.
Its bounded phone gate used the signed API-free correction sampleBDC56A80,
then the normal liveA6B10E5F was installed after independent acceptance. The
methods below were run individually, with the matching sole readiness argument;
do not run the entire class/suite. These completed gates are historical evidence,
not a request to repeat them on project load.

| Exact method | Sole readiness argument |
| --- | --- |
| `ManualResultEditSmokeTest#uneditedPreparedKoreanIsVisibleAndInsertsOnce` | `manualResultUneditedReady=true` |
| `ManualResultEditSmokeTest#editedKoreanInsertsOnlyFinalResultIntoChosenField` | `manualResultEditedReady=true` |
| `ReviewFlowSmokeTest#selectedRangeRefusesAndPreservesResult` | `reviewSelectionReady=true` |
| `ReviewFlowSmokeTest#acknowledgedButUnchangedCommitIsTerminallyUncertain` | `reviewUncertainReady=true` |
| `ReviewFlowSmokeTest#fixedKoreanSampleInsertsIntoEmptyFixture` | `reviewKoreanReady=true` |

Prefix each method with `com.koscribe.smoke.` for `-e class`. These tests require
the secure API-free REVIEW sample, not the live speech/translation APK. The final
edited-case harnessB226DC73/smoke74167290 waits passively for the exact Copy
control without clicking it or retrying Insert. The uncertainty run's actual
terminal cause was WINDOW_OR_FOCUS_CHANGED, not an isolated readback timeout.
