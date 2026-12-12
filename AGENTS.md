# KoScribe operating memory

## Start here

Read this file, `PROGRESS.md`, and the latest `SESSION_LOG.md` entry. Read
`README.md` for product requirements, `IMPLEMENTATION.md` for the phased plan,
and `docs/RESEARCH.md` when a technical decision needs its evidence.
`PROGRESS.md` is the single source of current state; keep history concise.

**Current phone build (December 12).** Use `main` for the daily build and
routine sync. The A35 has the signed manual compatibility candidate
`0F0156CD…` with the original helper restored. See the top of
`PROGRESS.md` for the current build flags, test status and remaining scope.
Andrew chose a shared empty-field rule for matching focused untyped
editors and a discarded focus query when translating in the floating
panel. Only an explicit Insert chooses a destination. On the current build,
Andrew confirmed one unsent spoken 요 Insert each in a fresh Gmail body,
a new ChatGPT chat and Google Messages with no second field tap. All
December 12 real-app trials and read-only observations are complete.
Do not repeat them or Send.

**November 29 restore.**
Local `main` integrated the tested app source (`5a66e51`) and the Korean Ear
Test changes at `5f7e543`. Its runtime source matched the phone build, and all
245 unit tests passed. The signed restore APK hash is
`1EA048F0D278A9E8BAF2553BCFED20CA635151832EBFFB5C5C300568DA386F78`.
On that APK, one spoken EN Insert each in an unsent Instagram comment and a
fresh ChatGPT chat was confirmed after one write. The build also retains the
November 27 reviewed Karrot manual Insert for a verified, untouched empty
composer, ordinary-editor diagnostics, Korean modes and Copy & close.
Automatic Insert remains off.
These results authorize no new real-app write trial.

## Work authorization and model roles

- On November 20 Andrew separately approved one fresh, unsent Karrot DM trial
  with the improved postcommit diagnostic. Use the fixed Korean phrase, an
  untouched empty field he chooses, SwiftKey and one explicit Insert tap.
  Keep both precommit reads, capture the terminal diagnostic, and restore the
  daily APK. This trial is complete. Andrew saw the phrase once, KoScribe
  stopped on a postcommit focused-node mismatch, and the daily APK was
  restored. Both real insertion claims are consumed.

- On November 20 Andrew approved the next Android 17 experiment, one explicit
  manual insertion of a fixed phrase in a freshly opened empty Karrot DM of
  his choice. Use the isolated trial build, SwiftKey and the visible Insert
  once button. Verify the outcome from KoScribe's code-only receipt and his
  observation, leave the draft unsent and restore the verified daily build.
  The single arm is consumed. Andrew saw the phrase once. KoScribe ended
  uncertain during postcommit verification, and the daily build was restored.

- On November 20 Andrew authorized one read-only check in a freshly opened
  empty Karrot DM of his choice. He opens the conversation and focuses the
  untouched composer with SwiftKey selected. After his readiness reply,
  KoScribe may compare two bounded reads of that focused field, its input
  session and cursor evidence. Keep writes and sending disabled and inspect
  no conversation history. The observation passed and the daily build was
  restored. The one-shot measurement is complete.

- On November 20 Andrew authorized one guarded manual Insert into the
  freshly opened, untouched signed test editor on Android 17. Use the
  prepared synthetic result, one explicit Insert with SwiftKey selected,
  and the existing guarded writer. Verify the destination, caret, commit
  counts and confirmation, then restore the daily build. After the charging
  pause, this trial passed and its one Insert authorization was consumed.

- On November 20 Andrew approved comparing KoScribe's decision in a newly
  opened, untouched empty test editor with the recorded post-clear refusal.
  Use the signed masked editor with SwiftKey and disable writes. The cleared
  case already has a saved trace. Restore the daily build afterward.

- On November 20 Andrew selected a receiver-side Wispr comparison in the
  signed test editor. Andrew dictates one fixed phrase using Wispr with
  SwiftKey selected. Observe which operations reach that editor and whether
  the phrase appears. Keep the daily KoScribe app installed. The trial covers
  only synthetic text in the owned editor.

- On November 20 Andrew authorized one deliberate tap in the signed empty
  fixture after a late text notification leaves Insert blocked. Compare it
  with the saved waiting trace. Observe the keyboard selection callback,
  original field and input session, zero caret and reported composition.
  A missing callback or changed session is inconclusive. Keep Insert disabled
  and restore the daily build after this comparison.

- On November 19 Andrew authorized comparing the delayed text-change
  notification with a real edit after clear in the signed, owned test
  editor. The comparison may take bounded read-only observations of the
  focused fixture while SwiftKey is selected. Keep Insert disabled, preserve
  the existing decision rule, and restore the verified daily APK afterward.

- On 2026-11-19 Andrew authorized an observation-only replay of the cleared
  field in the owned editor and made the A35 available. Reproduce the fixed
  type/select/clear sequence with SwiftKey and trace which delivered
  notification changes Insert readiness. Keep the writer disabled, finish
  before Insert and restore the November 17 daily APK afterward. The original
  writer checks and a real Karrot trial are separate scopes.

- On 2026-11-19 Andrew authorized porting the signed, owned-editor Karrot
  experiment from `dc7f6a0` onto the corrected Android 17 build and preparing
  the five remaining device checks. Work in `codex/karrot-android17` from
  `1c20a15`. Use the five-case protocol in docs/INSTRUMENTATION.md after
  Andrew confirms phone availability. The November 17 live APK is the restore.
  A real Karrot read or write trial and automatic insertion remain separate.

- On 2026-11-17 Andrew requested investigating and correcting manual Insert
  failing across previously supported apps, including KakaoTalk. This work is
  isolated on `codex/insertion-regression` from accepted MVP checkpoint
  `9aee9cf` (app source `d40cd21`); the main checkout and paused Karrot work at
  `dc7f6a0` remain preserved. Diagnose the existing manual path first; do not
  resume automatic insertion or the unaccepted Karrot writer. Andrew made the
  USB-connected phone available for controlled tests, starting in the owned
  fixture. Preserve the installed APK and live key; no uninstall/data clearing,
  real conversation inspection, Send, or uncertain-write retry. Record fresh
  results before claiming compatibility or installing a correction for use.
- On 2026-11-05, after the automatic mid-caret experiment refused before write,
  Andrew proposed returning to the proven manual workflow and checking/editing
  the Korean on the result screen. This manual MVP is the current priority.
  Show the prepared Korean, let the user save corrections with SwiftKey, and use
  the saved version for explicit Insert or Copy & close. Only the user's Insert
  tap captures a destination. Keep uncertain writes terminal, live credentials
  private, and the regular baseline available. Park the automatic experiments
  and external compatibility work until deliberately reopened. This supersedes
  the earlier no-preview design choice.
- On 2026-11-05 Andrew explicitly resumed the goal with the revised plan after
  outside-advice review. The prior sleep pause no longer applies. Implement and
  independently review the API-free, hard no-write owned-fixture comparison of
  ReviewActivity and focusable accessibility-overlay English review described
  in PROGRESS. Preserve actual SwiftKey editing, target/context/caret observations,
  changed-field/rebinding negatives, and the existing writer/manual baseline.
  This authorizes the probe, not a weaker insertion policy or external-app trials.
  Build/review before fresh phone-readiness confirmation and device tests.
- On 2026-11-04 Andrew reopened work on automatic insertion after English
  approval and compatibility with Karrot, OpenAI dot and other failed editors,
  asking us to choose one goal. The selected active goal is automatic
  translate-and-insert. This supersedes the October26 automatic-work deferral
  below. First implement/review the measured own-review window continuity fix
  and test in the owned fixture; keep default/release OFF and the tested manual
  fallback. External automatic eligibility still needs separate reviewed
  acceptance. Prior real-app read/write trial scopes are not renewed. Preserve
  SwiftKey, existing text, no-Send, one-attempt and credential/privacy rules.
- On2026-10-26 Andrew deferred the difficult automatic Translate & insert work
  and prioritized an MVP. Keep manual Insert plus Copy & close (explicitly
  selected); do not resume paired-occlusion/automatic-destination work. Fix the
  bubble failing to return after completion when he taps the same editor with
  SwiftKey still open. After the tap-rearm candidate failed his Karrot check,
  Andrew explicitly chose to keep the small collapsed Ko bubble available while
  SwiftKey is open after Copy/confirmed Insert; close only the result panel.
  This supersedes the earlier completion-hide requirement; explicit Hide remains.
  Investigate Karrot's manual insertion refusal from the
  existing own diagnostic code before any compatibility change. His suggestion
  that verification may be unnecessary is not a measured failure cause. Keep
  preservation, no-Send and no-retry-after-uncertainty safeguards; Copy & close
  is the agreed recovery for unsupported editors. Use bounded focused-editor
  diagnostics, not conversation history or another speculative Insert attempt.
- Andrew authorized Phase 1 implementation on 2026-10-23. Build and review
  the API-free feasibility prototype; do not advance beyond its device-test
  gate without the required results. Later phases remain gated.
- Phase1's bounded feasibility gate was met on2026-10-24: current guarded
  sample insertion passed in Kakao, Google Messages and Instagram, together
  with documented synthetic/unit/source safety evidence. Proceed to Phase2
  speech/credentials under the selected on-phone-key approach. Broader
  lifecycle/geometry/same-view switch-back remain explicit later limitations.
  Keep the tested REVIEW sample baseline; speech is a separate explicit debug
  flag, release/default disabled until reviewed. Andrew subsequently saved a
  personal key privately and confirmed DeveloperStuff backup; actual speech
  tests have begun. Never rerun fake-key/deletion or missing-key setup tests
  against his live credential. PROGRESS owns current device evidence.
- Phase2's bounded gate was met on2026-10-25: deliberate offline failure and
  fresh online review/Cancel passed, together with prior actual ASR/edit/Insert,
  setup, control and unit/source evidence; Astra/xhigh accepted the gate.
  Andrew then requested stopping. Phase3 translation is the next planned work,
  not yet implemented. Preserve the live key, explicit debug/default-OFF boundary
  and existing insertion rules. Broader lifecycle and original readiness cause
  remain open; this grants no new real-app insertion trial.
- On2026-10-25 Andrew resumed and explicitly authorized starting Phase3 Korean
  translation with 요/반말, retaining the safety checks. Use the existing live
  on-phone key and gpt-6-luna/xhigh; no secret extraction or credential changes.
  Build/review before requesting USB. Start device acceptance in the owned test
  editor; no previously consumed real-app insertion scope is reopened.
- On2026-10-25 Andrew explicitly authorized trying one-button Translate & insert,
  with manual Insert fallback when the original field/cursor cannot be verified.
  He accepted starting in test mode. Preserve the manual baseline and every fresh
  precommit/postcommit safeguard. A separate default-OFF debug candidate may
  remember a transient read-only original intent at deliberate mode selection;
  this is not a live write transaction or permission to rearm an invalidated one.
  Verify original field/root/caret/context and narrow review-return continuity
  before a new guarded transaction. No match/uncertain continuity means manual
  fallback before any write; an ambiguous attempted write remains terminal.
  Initial automatic eligibility is restricted to the owned smoke fixture;
  external apps retain manual Insert pending separate reviewed acceptance.
- Andrew subsequently authorized continued scoped KakaoTalk self-chat
  diagnostics using recording -> Stop -> Cancel, without inserting or sending.
  This scope permits repeat non-inserting diagnostics as needed; do not ask
  again for the same scope. Inspect only the focused field/root metadata and
  code-only timing/state, never conversation history. The earlier one-sample
  insertion trial is complete and must not be rerun under this authorization.
- Andrew then authorized the experiment isolating bubble collapse from
  recording-panel startup. Controlled no-insertion baseline/collapse/panel
  comparisons are within scope; keep the same focused-field privacy limits,
  existing guards, and original capture. Never rearm an invalidated session.
- Andrew subsequently authorized fixing recording-panel startup and testing
  without inserting or sending. A nonfocusable overlay candidate is in scope;
  retain terminal invalidation, original target continuity, and microphone
  cleanup. This does not reopen the completed insertion trial.
- After the window diagnostics, Andrew explicitly selected: finish review,
  tap the intended destination field, then tap Insert. Implement recording/
  review and destination insertion as separate transactions. Do not capture
  a destination during recording; only a later explicit insertion action
  creates a fresh guarded capture. Current real-app tests remain non-inserting.
- On 2026-10-24 Andrew explicitly authorized a synthetic test omitting the extra
  destination tap when its intended cursor is already restored. Floating Insert
  must still create a fresh capture with all checks. That manual synthetic case
  passed. Check the intended field/caret, tap it only when selection or cursor
  placement is needed, then tap Insert. Do not assume every app restores focus.
- Once implementation is authorized, use subagents for coding with
  `gpt-6-sol` / `xhigh` (Extra High), and independent checking with
  `gpt-6-astra` / `xhigh`. Explicit model overrides require fresh-context
  subagents; provide their task, constraints, and authoritative file paths.
- On 2026-11-04 Andrew additionally authorized Astra Ultra for coding or
  checking when useful. Use it for difficult work at the overseer's discretion;
  this permits upgrading those roles without another permission request.
- Main agent is planner and overseer. Andrew requested Astra Ultra for that
  role; do not claim the active runtime setting was verified or changed
  merely because it is requested. Do not silently substitute GPT-6.1 Sol.
- Implement and test in phases. Record review and device-test results before
  advancing; never describe an untested phone behavior as working.
- On 2026-10-24 Andrew prioritized bubble lifecycle before further capabilities:
  appear while editing/keyboard visible, allow dragging with saved position,
  and disappear after Copy or successful insertion. Active recording/review
  still needs explicit controls and reliable microphone cleanup. Visibility
  observation is separate from destination capture or insertion eligibility.
  Use Astra Ultra subagents when a problem is very difficult.
- Andrew then authorized editable English review and bubble dismissal after
  Copy or confirmed insertion. Implement this in a separate debug REVIEW arm,
  preserving the tested RESELECT baseline and default OFF. Synthetic Copy and
  insertion checks are in scope; real-conversation tests remain non-inserting.
  A commit request returning is not success. Require observed same-destination
  text/caret confirmation before dismissal; an ambiguous attempted commit must
  never regain Insert through retries, editing, or stale callbacks.
- On 2026-10-24, after measured persistent composing metadata on an exact inserted
  result, Andrew explicitly approved changing postcommit confirmation: a live
  transaction may confirm only verified original destination/session, exact
  expected context and collapsed caret even if the result is still marked
  composing. Keep every precommit guard, styled reads, and one-attempt rule.
  Composed nonmatches remain immediately uncertain; ended uncertain transactions
  never become confirmed later. This grants no real-app insertion trial.
- After the seven scoped checks passed, Andrew separately approved one new
  manual unsent insertion of "안녕하세요. 10분 후에 도착할게요." into an empty
  Kakao self-chat composer on the secure REVIEW build. One floating Insert only;
  stop on refusal/uncertainty/interruption, no retry or Copy/Paste substitute.
  Verify user report and own diagnostic counters; no conversation inspection.
  That trial passed and is complete (see PROGRESS); it is not recurring authorization.
- Andrew then approved one manual unsent fixed-sample insertion in each of
  Google Messages and Instagram before speech implementation. Use the same
  Korean sample and empty-field procedure; inspect each result before moving
  on. No retry, Copy/Paste substitute, or Send; no conversation inspection.
  PROGRESS tracks which one-attempt scopes remain. Do not request this same
  approval again while those authorized trials are pending.
  Google Messages and Instagram passed; both one-attempt scopes are consumed.
- Andrew authorized dismissing the visible save-password prompt with its
  "No, thanks" action during testing. This permits a narrowly targeted
  Android system negative-button helper, not credential reads, saving entries,
  blind Back/coordinate actions, or changing Proton Pass/global autofill settings.

## Nonnegotiable product constraints

- Android floating bubble is the main interface. Keep Microsoft SwiftKey as
  the selected keyboard. Do not create a replacement keyboard/IME service.
- The bubble must offer a better experience than the accepted fallback:
  launcher app -> microphone -> editable English -> choose 요 or 반말 ->
  translate -> Copy & close -> user long-presses the intended field and pastes.
  Keep this fallback available as an architectural direction; do not spend
  indefinitely on direct insertion without demonstrated user benefit.
- Per message: open bubble, choose `요`, `반말`, or `EN` to begin recording,
  then Stop. Keep the selected output mode visible during recording.
- Initially show an editable English transcript for every message. Translate
  only after confirmation; prepare the result before any insertion transaction.
  Add an option to skip review only in a later phase.
- Korean modes are conversational 해요체 and casual 반말. Do not add a
  습니다 mode. English output is secondary, but approved in the selector.
- Andrew's November 29 design preference for manual Insert is to err on the
  side of fewer checks and use a method that works across apps. When a window
  reports a general screen update, prefer using the existing final check of
  the intended field, text and cursor to decide whether Insert can proceed.
  Keep protection against writing to a changed field or writing twice.
- In the manual baseline, after transcript confirmation/translation Andrew checks the intended field
  and cursor, taps it if needed, then taps Insert. Capture/check that explicit
  destination afresh and insert
  only when verified safe. Never inherit an invalidated transaction. Preserve
  existing text. Refuse uncertain selection, changed target, or ambiguous
  insertion; keep the result available for explicit recovery.
- The authorized one-button candidate may skip that manual action only after
  proving the saved original intent still matches. Idle bubble visibility remains
  metadata-only; never read/retain destination text merely because the bubble appears.
- Never send messages, activate editor actions, emulate Enter, or tap Send.
  Never let translation output issue UI commands.
- Do not use whole-field replacement (`ACTION_SET_TEXT`) as an insertion
  shortcut. No blind retries after an ambiguous commit.

## Credentials and privacy

- Andrew selected a personal-use app with a key entered by him on the phone.
  Plan Android Keystore-backed encryption of the stored credential, no
  bundled key, and no secret in Git, APK resources, build constants, logs,
  crash reports, prompts, or documentation.
- Credential architecture must be agreed before implementation. The chosen
  approach is recorded in `IMPLEMENTATION.md`; changes require discussion.
- Never print credential values. Do not reuse another project's key silently.
  Prefer a dedicated KoScribe key with restricted permissions, budget alerts,
  and a verified hard spending limit where supported; alerts are not a cap.
- Keep the original Android debug signing keystore used for the installed app
  outside Git and backed up in `DeveloperStuff`; it is required for in-place
  updates from another computer. API-key backup does not cover this signing key.
- When an API key, debug/release signing credential or other required private
  file is first created/changed or its
  backup is unconfirmed, remind Andrew to back it up in Cryptomator
  `DeveloperStuff`. If shared MindHub is available, update its non-secret
  portable-secrets checklist with purpose and confirmed backup status only.
- Inspect only the local editor context needed for safe insertion. Do not
  upload chat history, existing field contents, screenshots, or contacts.
  Send dictated content only; do not retain audio/transcripts by default.
- Andrew requested visual observation of the synthetic experiment on Oct24.
  Temporary screenshots of the owned fixture/KoScribe UI with fixed test content
  are in scope; real-app conversation screenshots are not. Explicit debug REVIEW
  visual builds are for that session only. Restore the saved secure APK afterward
  and before real-app work. Capture after a readiness reply; stop on interruptions,
  remove temporary images, and never commit them or record caller details.
- Gitignore is a precaution, not proof: inspect staged files and scan for
  secrets before every publish. Never commit personal recordings or chats.

## Memory maintenance

Keep later feature ideas and deferred acceptance work in
`CHANGES_PROPOSED_FOR_LATER.md`, linked from README/PROGRESS. Update that standing
list when decisions change; SESSION_LOG alone is not the backlog. A proposed
item does not reopen deferred implementation or consumed real-app test scope.

Update current state and a brief dated session entry after meaningful work.
Label proposals, user decisions, documentation findings, and measured device
results distinctly. Use Asia/Seoul dates for session notes.
