# KoScribe

Personal Android dictation app: speak English and insert natural Korean or
spoken English into the intended text field, while continuing to use
Microsoft SwiftKey.

**December 12 compatibility build.** With SwiftKey visible, the floating
panel can now show the English transcript in all three modes. Choose
**Translate** for Korean, **Confirm English** for EN, or **Edit English**
to open the full editor. Review the result and tap **Insert** once.
If the keyboard closed, tap the intended text box first. If KoScribe
cannot confirm an attempted write, check the field before pasting anything.
**Verified on the A35.** Start in an empty Google Messages field, a blank
Gmail body or a new ChatGPT prompt. Tap the field to show SwiftKey, then
open Ko. After translating, go straight to **Insert**. Andrew confirmed
one Korean result in each app without tapping the field again.

The review panel expires after three minutes. In apps that provide limited
field information, try a fresh, empty composer. For an existing draft or
signature, use **Copy & close** and paste at the intended cursor if Insert
refuses before writing.
See [current build flags and test results](PROGRESS.md#december-12-manual-insert-compatibility).

**November 29 restore build.** The signed A35 APK from combined app source
checkpoint `5a66e51` plus the Korean Ear Test overlay matched SHA-256
`1EA048F0D278A9E8BAF2553BCFED20CA635151832EBFFB5C5C300568DA386F78`.
It keeps 요, 반말 and EN, explicit manual Insert, Copy & close, and automatic
Insert off. On that APK, spoken EN appeared once after one confirmed
write in an unsent Instagram comment and once in a fresh unsent ChatGPT chat.
Local `main` includes the combined daily source at `5f7e543`. It built
successfully and all 245 unit tests passed at that checkpoint.

**Daily workflow.** With SwiftKey showing in the intended field, open Ko,
choose 요, 반말 or EN, dictate, then tap Stop and confirm the English. Translate
for Korean or use the English result for EN. You can edit the Korean result
or tap Insert. In a freshly opened, verified empty Karrot DM, Andrew verified
direct Korean Insert without tapping the message box a second time. If KoScribe
cannot confirm a write, check the message box before using Copy & close and
manual Paste.

**Earlier acceptance.**
Fixed Korean insertion passed in empty KakaoTalk, Google Messages and Instagram
fields. Synthetic checks cover preservation of surrounding text, selected-text
refusal, uncertain commits without retries, editable review, and dismissal after
Copy or confirmed insertion. Manual SwiftKey editing and insertion also passed
with the destination cursor already restored. Broader daily-use reliability
remains untested; these results apply to the builds recorded in
[device acceptance](docs/DEVICE_TESTS.md).

The separate [Phase 2 candidate](docs/PHASE2.md) adds private on-phone API key
entry and real English transcription after Stop. Source review, unit tests and
setup checks preceded private key entry. Real speech review/Cancel and
SwiftKey-edited insertion passed in the test editor. Recording-control visibility
and active Cancel also passed. Offline failure followed by a fresh successful
recording/review/Cancel passed on October25. Broader daily-use reliability remains
untested, including the cause of a morning service-readiness incident. The
[Phase 3 candidate](docs/PHASE3.md) adds confirmed-English translation to 요 or
반말 using the same saved key. Independent source review and all 64 unit tests
passed. The first real 요 translation of edited English and guarded insertion
passed in the test editor, verifying account access. A reviewed button-layout
update is included in the current MVP; the distinct 반말 trial and broader quality
and reliability checks remain pending.
The [Phase 1 sample build](docs/PHASE1.md) remains available
without an API key; ordinary and release builds default to OFF. See
[PROGRESS](PROGRESS.md) for the current installed build and next action.

## Agreed interaction

The manual MVP installed on November 5 shows the translated Korean on the
result panel. Read it and save any corrections before tapping **Insert** or
**Copy & close**. The installed-build status
and acceptance evidence are in [PROGRESS](PROGRESS.md). Work on automatic
insertion is deferred. Repeat bubble use in the same editor is phone-tested.
The floating button uses the selected [Spoken K design](docs/design/floating-button/README.md)
with a light gray, slightly translucent body. Copy & close supports normal manual Paste
when an app's editor cannot be verified for Insert.

1. Tap an editable text field to show the keyboard and the floating bubble,
   then tap the bubble. The idle bubble stays hidden outside editing. Drag it
   to a preferred position; remember that position across uses.
2. Tap one of three visible choices to start recording:
   - **요**: polite conversational Korean (해요체).
   - **반말**: casual Korean.
   - **EN**: English dictation without Korean translation.
3. Speak; the chosen label remains visible. Tap **Stop**.
4. Review the captured **English text**. Correct it with **Edit**, then choose
   **Translate** (Korean modes) or **Use English** (EN). **Cancel**
   discards the session. Review appears for every message initially; a skip
   option can be added later.
5. Read the Korean on the result panel.
   To change it, tap **Edit**, correct it using SwiftKey, then tap **Done**.
   **Discard edits** keeps the last saved version. For insertion, check the
   intended message field and cursor.
   Tap the field if you need to select it or reposition the cursor, then tap
   **Insert** in the floating box. KoScribe captures and checks that destination
   afresh before insertion. Alternatively, use **Copy & close** and paste the
   saved Korean in the destination app. EN skips translation. If the check fails, keep the result for an
   explicit new destination attempt; never silently retarget or retry a commit.
6. After successful insertion or explicit Copy, close the result panel. Keep the small collapsed K bubble
   available while SwiftKey remains open so another message can begin. Hide it
   when the keyboard closes or when you explicitly choose Hide. Review/edit in
   the destination app and press Send yourself.

Each message requires an explicit mode choice. No hidden gesture determines
politeness. There is no 습니다 output mode. English review precedes translation.
The result panel is also the Korean review, with no extra approval to Insert. Cancel,
error recovery and the supporting settings screen still need detailed design.
Contextual visibility, dragging, remembered position, and the selected floating
icon have bounded phone-test evidence; broader reliability remains open.

The separate destination-selection step was chosen after the A35 startup
diagnostics on 2026-10-23. Recording/review does not depend on an earlier editor
binding. Explicit Insert creates a fresh guarded destination transaction.

The extra field tap was successfully omitted in one manual synthetic test when
the intended cursor was already restored after English review. Keep that check
explicit; other apps may return focus differently.

## Minimum useful fallback

Andrew specified this on 2026-10-24: open KoScribe from the home-screen icon,
tap its microphone, dictate English, review and edit the English with SwiftKey,
choose 요 or 반말 to translate, then tap Copy & close. He manually long-presses
the intended message field and pastes. A separate Close control is also useful.
The bubble/direct-insertion design must demonstrate a benefit over that simpler
workflow; the fallback is an accepted product direction, not yet implemented.

The current bubble already supports Copy & close. An October 26 metadata check
found that Karrot's input lacked the accessibility properties used by the
ordinary guarded path. The later reviewed daily route passed for a freshly
opened, verified empty Karrot composer with one explicit Insert; use Copy &
close and normal Paste if that route refuses or cannot confirm. Real
speech→review→Copy and continued bubble availability passed in Karrot on
October 26. Launcher-only operation remains an alternative architecture for
later.

## Initial device and apps

- Samsung Galaxy A35 5G; Android 16, One UI 8.5 (verified on the connected phone).
- Microsoft SwiftKey remains the keyboard; Wispr Flow remains installed.
- First destinations: KakaoTalk, Instagram DMs, and the SMS/RCS app.
- Default SMS/RCS app is Google Messages; Samsung Messages is also installed.
- Long-term platform: Android. Personal-use distribution is the starting
  assumption; installation/update method is not yet settled.

## Core requirements

- Preserve meaning, names, numbers, dates, negation, and uncertainty.
- Match the selected Korean speech level consistently; polite output should
  sound conversational, not like a formal business letter.
- Insert at a verified caret without unintended replacement of existing text.
- Never send, submit, or trigger an editor action automatically.
- Keep message processing transient. No chat-history ingestion is needed.
- User enters their own API key on the phone; protect it locally and keep it
  outside Git and the APK. No backend is selected for the first version.
- Translation model: GPT-6 Luna with Extra High reasoning (`gpt-6-luna`,
  `xhigh`). First account-access test passed; broader quality/latency testing continues.
- Speech recognition: OpenAI cloud transcription first, using the currently
  recommended `gpt-transcribe` recorded-audio workflow. Some extra processing
  time is acceptable; measure it rather than assuming a fixed latency target.
- Prove phone/editor integration before investing in full speech/translation.

## Project memory

- [AGENTS.md](AGENTS.md): durable work rules and constraints.
- [IMPLEMENTATION.md](IMPLEMENTATION.md): architecture proposals and phase gates.
- [PROGRESS.md](PROGRESS.md): current status, unresolved decisions, next action.
- [Changes proposed for later](CHANGES_PROPOSED_FOR_LATER.md): standing improvement
  list, remaining acceptance work, and the Wispr notification reference.
- [SESSION_LOG.md](SESSION_LOG.md): concise work history.
- [Research](docs/RESEARCH.md): dated official sources and limitations.
- [Device acceptance](docs/DEVICE_TESTS.md): measured results and pending checks.

## Prototype build

With JDK 17+, Android SDK 36 / Build Tools 36.0.0, and the environment configured
as described in [Phase 1](docs/PHASE1.md):

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. Build output,
credentials, recordings, and transcripts are excluded from Git. This command
builds the default OFF variant; see Phase 2 for the explicit speech candidate
and Phase 3 for the opt-in translation candidate.
