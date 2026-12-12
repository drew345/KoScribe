# Current progress

Updated: 2026-12-12 (Asia/Seoul).

## December 12 manual Insert compatibility

**Result.** On the installed build Andrew confirmed one spoken 요 Insert
each in Google Messages, a new blank Gmail body and a fresh ChatGPT chat.
All three went straight from Translate to Insert with no second field tap.
The panel closed each time. KoScribe confirmed three writes in three
attempts. All tests stayed unsent. The December 12 test permissions are
consumed. Existing email drafts, signatures and return from explicit
editing need separate evidence.

Andrew prioritized Korean dictation in Google Messages, followed by Gmail
and ChatGPT. He identified the final three taps on the November build as
Messages. The A35 reported
`INPUT_NOT_STARTED` at each tap and zero writes for that draft. The earlier
three editor-type refusals cannot be attributed to an app. See the
[phone record](docs/DEVICE_TESTS.md#december-12--manual-insert-across-editors).

The current signed build installed on the A35 is
`app/build/manual-compatibility-20261212/focus-at-translate.apk` with verified SHA-256
`0F0156CD85D620AB06ABFD8EEBEF95EF289F8D3DBE5E55162CC5F33BDCC3F7C6`.
SwiftKey, microphone permission, the original app identity and Ear Test grant
were preserved. The original signed helper was restored. Build this configuration with

```powershell
.\gradlew.bat :app:assembleDebug -PkoscribeStartupArm=REVIEW -PkoscribeSpeech=true -PkoscribeTranslation=true -PkoscribeAutoInsert=false -PkoscribeKarrotReviewedInsert=DAILY_BOTH -PkoscribeInstagramEnglishPreview=true -PkoscribeManualCompatibility=true
```

On eligible SwiftKey inputs, English review and Korean translation
stay in the floating panel unless the user chooses **Edit English**. Ordinary
manual Insert can continue past generic window updates to the final field,
text and cursor checks. The reviewed ChatGPT empty-field writer now also
accepts translated speech in 요 and 반말. Explicit Insert, Copy & close,
terminal uncertainty and automatic Insert off remain in effect. On Android 17,
a verified text session with a focused, untyped node now uses the same
empty-field rule across apps outside the existing Karrot and ChatGPT
routes. It requires an untouched input with a separate zero cursor and two
matching empty reads. A change of offset, target or cursor blocks the write.

The earlier Messages-tested build is available for in-place restore at
`app/build/manual-compatibility-20261212/candidate.apk`, SHA-256
`41E6E7DAC78C44E7806D8C3B3667EA319168196A3CC54CD697DB4732771D2948`.

The installed update reuses the Insert tap's binding directly, removing
two repeated lookups before the first guarded read. At Translate a single
focus query gives an editor time to update. Its result is discarded.
Only Insert binds the destination. Andrew chose this rule across matching
apps. Keep precommit checks, no Send and no retry after an uncertain write.

**Verification.** All 271 host tests passed for the two test configurations,
the current daily flags and default settings. Lint reported 0 errors and
60 warnings. Release compiled with the new flags off. The
[signed floating editor](docs/INSTRUMENTATION.md#manual-compatibility-with-floating-korean-review)
confirmed a middle-cursor insertion with the surrounding text preserved.
The six final [focused editor checks](docs/INSTRUMENTATION.md#focused-empty-fields-with-a-missing-node-input-type)
covered two cursor formats. Stable writes confirmed once, switches before
dispatch wrote nothing and switches during confirmation stayed uncertain
without retry. See the [phone record](docs/DEVICE_TESTS.md#december-12--manual-insert-across-editors)
for each earlier failure and the signed observer runs.

The previous Gmail-tested build is
`app/build/manual-compatibility-20261212/focused-empty-daily.apk` with SHA-256
`69E33C8C8FB9B61565670BDD9A8D4C6F8C67EF7F8825328F4690B1B813CC4A28`.

## Current tested combined baseline and local handoff

The November 29 restore APK was built from `5a66e51` with the Korean Ear Test handoff. Its verified SHA-256 is `1EA048F0D278A9E8BAF2553BCFED20CA635151832EBFFB5C5C300568DA386F78`. It offers 요, 반말 and EN, manual Insert and Copy & close. Automatic Insert is off. SwiftKey and the Ear Test read grant were active on December 12 before testing.

On this APK, Andrew confirmed that his spoken English appeared once in an Instagram comment with SwiftKey visible and no second field tap. It also appeared once in a fresh ChatGPT chat. Both drafts stayed unsent, and the app recorded one confirmed write in each. The corrected source passed independent review and 241 host tests before installation. [Device receipts](docs/DEVICE_TESTS.md#combined-candidate-with-instagram-english-preview).

Local `main` integrated the November 29 daily source and Ear Test changes at `5f7e543`. A fresh build succeeded and all 245 unit tests passed. The original restore is `app/build/daily-instagram-chatgpt-20261129/koscribe-daily-instagram-chatgpt-corrected.apk`.

Use the original signing key and these Gradle flags for the November 29 configuration.

```powershell
.\gradlew.bat :app:assembleDebug -PkoscribeStartupArm=REVIEW -PkoscribeSpeech=true -PkoscribeTranslation=true -PkoscribeAutoInsert=false -PkoscribeKarrotReviewedInsert=DAILY_BOTH -PkoscribeInstagramEnglishPreview=true
```

Use `main` for the daily build and routine sync.

The tested Korean Insert for a fresh, untouched empty Karrot DM is on `main`. The GitHub tag `archive/2026-11-29/karrot-insertion` preserves the 11 earlier experiment commits at `dc7f6a0`. Three Instagram experiments have local archive tags under `archive/2026-11-29/` named `instagram-comment-preview`, `instagram-en-preview` and `instagram-review-preview`. Recovery copies of the retired branches and 12 secondary worktrees are in `C:/AI/Codex/Backups/Archives/KoScribe/2026-11-29-git-cleanup`.

## November 29 investigation and gates (historical)

### ChatGPT composer Insert investigation

Andrew reported that manual Insert fails in a ChatGPT chat when he dictates in EN. The ordinary writer uses the same destination checks for EN and Korean there. The November 27 daily Karrot path applies only to Korean in a fresh, verified empty composer. Instagram DMs have worked. In the November 21 comment test, refocusing the same field after English review made it recognizable again and enabled one confirmed Insert.

The USB-connected A35 matched the November 28 daily APK below, with SwiftKey selected and automatic Insert off. EN Insert in an empty ChatGPT composer stopped twice before the text read, with zero writes: once through Andrew's normal flow and once after a tap in the same composer. SwiftKey remained visible. The node matched the keyboard editor's package but reported neither focused nor editable, the same flags seen in the ordinary Karrot refusal. The subsequent comparison used the existing no-write observer to check input-session and cursor evidence in a freshly opened, untouched empty ChatGPT composer. [ChatGPT device evidence](docs/DEVICE_TESTS.md#november-29--chatgpt-composer-and-en-insert) and [manual Insert triage](docs/INSTRUMENTATION.md#triage-manual-insert-across-editors).

After Andrew opened a fresh empty ChatGPT composer and confirmed readiness, the Ear-enabled observer at `e1900d6` returned two relative empty samples with local cursor zero and stable input and node identity. The input session independently reported initial cursor zero. Composition stayed unknown, with no unresolved mutation, destination capture or write. Andrew asked at that stage to keep experimental APKs installed between checks. The hash-verified November 28 daily APK remains available on disk. [Probe and test record](docs/DEVICE_TESTS.md#november-29--chatgpt-composer-and-en-insert).

The isolated `EN_FIXTURE` and `CHATGPT_EN` builds at `66a5efb` reuse the guarded empty-field writer with an explicit Insert for one fixed English sample. Source review passed, 233 unit tests passed and both Ear-enabled APKs built. All three signed A35 fixture gates passed: one exact EN write in the stable editor, zero writes when a lookalike took focus before commit, and terminal uncertainty after one write when the lookalike took focus before the original field returned its exact postcommit sample.

**ChatGPT fixed EN Insert passed.** Andrew saw the sample appear once in a fresh empty ChatGPT composer and left it unsent. KoScribe recorded two precommit reads, one commit request and exact same-field confirmation at 70 ms. It cleared its result. The `CHATGPT_EN` experiment (`0DFBCC7D…`) used its separate one-shot allowance. [Live receipt](docs/DEVICE_TESTS.md#november-29--chatgpt-composer-and-en-insert).

**ChatGPT spoken EN Insert passed.** Andrew confirmed his normal spoken English inserted correctly. The live receipt shows two precommit reads, one write, exact confirmation at 76 ms and draft `NONE`. The `CHATGPT_SPEECH` build at `89a475b` (`4573BFA2…`) used its one-shot allowance. This experiment exposed EN only and had translation and automatic Insert off. Independent review and 235 host tests passed. Its writer was later integrated into the combined build described above, which retains 요 and 반말. [Spoken Insert receipt](docs/DEVICE_TESTS.md#november-29--spoken-en-insert-in-chatgpt).

### Instagram keyboard and Insert recheck

Andrew located both surfaces: an Instagram DM and a comment under someone else's post. On the ChatGPT experiment he saw SwiftKey disappear in both. A tap in either composer brought it back, and Insert still refused. The receipts ended at the trial's target gate with `COMMIT=NO` and no destination observations. The commit total stayed at one from ChatGPT. The keyboard behavior is user-reported; the ordinary Instagram comparison on the verified November 28 daily build followed below. [Instagram recheck](docs/DEVICE_TESTS.md#november-29--instagram-dm-and-comment-on-the-chatgpt-test-build).

At Andrew's request, restored the November 28 daily APK (`8A436295…`) for the comparison. Verified speech, translation, SwiftKey, microphone permission, the Ear Test read grant, idle draft and zero writes at baseline. On that build Andrew saw SwiftKey disappear in both Instagram fields. The DM inserted without a second tap. The comment refused while its input session was absent, then confirmed after Andrew tapped its box to bring SwiftKey back. The comment stayed unsent under Andrew's control. [Daily comparison and receipts](docs/DEVICE_TESTS.md#november-29--instagram-dm-and-comment-on-the-chatgpt-test-build).

The comment investigation targeted input-session preservation through review. Both hard-no-write fixture builds from `72f0fef` passed on the A35, using signed runner source `723e000`. The no-edit Activity finished and restarted input twice. Its return samples found a fresh session. The nonfocusable preview kept the original session with zero starts or finishes and a matching field, context and caret. Both recorded zero captures and writes. [Paired device evidence](docs/DEVICE_TESTS.md#november-29--paired-review-surfaces-in-the-signed-empty-editor).

**Instagram empty-comment preview observation passed.** Andrew chose a fresh empty comment, reported SwiftKey visible after confirming the fixed English and left the field untouched. The receipt matched the original field, input generation, empty context and zero caret at both returns, with zero starts, finishes, captures or writes. The signed read-only APK is from `be60c3d` (`17000573…`). [Live read-only evidence](docs/DEVICE_TESTS.md#november-29--nonfocusable-preview-in-a-fresh-instagram-comment).

**Ordinary EN Insert after preview passed in the signed fixture.** `faf7c29` on `codex/owned-english-preview` used the regular writer. After recording, fixed EN preview and Confirm, the fixture's original middle caret got one exact insertion preserving both sides, with no intervening field tap. Independent review, 237 host tests and the A35 Insert receipt passed. The combined daily APK (`712649A6…`) and prior signed helper were restored at that stage. A separately scoped Instagram Insert trial followed, and spoken EN through the corrected combined preview later passed as recorded above. Editing through that preview remains untested. [Owned Insert result](docs/DEVICE_TESTS.md#november-29--manual-insert-after-english-preview-in-the-signed-editor).

The spoken EN trial at `3ac8377` (`98E03803…`) passed independent review and 240 host tests. Andrew saw SwiftKey stay visible. The first empty-comment check passed, then a window content-change notification invalidated the attempt before the second text read. The receipt shows zero writes and a ready English draft. The event source and change subtype were not recorded. The trial's single tap is spent. [Spoken comment test](docs/DEVICE_TESTS.md#november-29--spoken-english-preview-and-manual-insert-in-an-instagram-comment).

The signed read-only **Check comment** build `cb29155` (`934B6E62…`) was installed after the previous draft was cancelled. It passed independent review and 242 host tests. Andrew completed the check. The first empty-field read passed, no window content notification arrived before the decision, and the observer ended without a second read or a write. The original notification’s source and subtype remain unknown. The read-only check is spent. The combined daily APK (`712649A6…`) is archived. [Read-only follow-up](docs/DEVICE_TESTS.md#november-29--spoken-english-preview-and-manual-insert-in-an-instagram-comment).

**Spoken EN Instagram comment Insert passed without a retap.** On trial build `7a9350c` (`3513657E…`), Andrew saw SwiftKey stay visible and his sentence appear once. He left the comment unsent. The ordinary writer passed both checks, made one write, confirmed the result and cleared the draft. The trial's timestamp rule did not trigger during this insertion. [Test record](docs/DEVICE_TESTS.md#november-29--spoken-english-preview-and-manual-insert-in-an-instagram-comment).

**Combined-build acceptance.** The corrected combined build at `5a66e51` on the historical `codex/daily-instagram-english-preview` branch was installed. Its on-device SHA-256 matched `1EA048F0D278A9E8BAF2553BCFED20CA635151832EBFFB5C5C300568DA386F78`. On the preceding combined APK (`2c0e8ea`), the separate review Activity opened, SwiftKey disappeared at Confirm and Insert stopped at `INPUT_NOT_STARTED` with zero writes. The correction lets the new preview finish layout and keeps Confirm in that preview. The combined build retains the ChatGPT writer and all three modes. Independent review and 241 host tests passed. SwiftKey and the Ear Test grant were preserved. Spoken EN Insert in a fresh Instagram comment passed on this combined APK. Andrew saw the small English Preview, SwiftKey stayed visible, and the sentence appeared once without a retap. He left it unsent. The receipt confirmed the preview, both editor checks and one write. Spoken EN Insert also passed in a fresh ChatGPT chat on the same APK. Andrew saw his sentence appear once and left it unsent. KoScribe confirmed the exact result after one write. Both planned phone checks are complete. [Combined build](docs/DEVICE_TESTS.md#combined-candidate-with-instagram-english-preview).

## Earlier ChatGPT-only combined candidate

Andrew requested integrating the verified ChatGPT spoken EN writer with the regular Korean modes and approved installing the candidate before disconnecting. Source `fbdfb49` on `codex/daily-chatgpt-insert` adds ChatGPT EN to the known empty-field route with its writer bound to the verified package. It retains the Korean Karrot route, ordinary Insert elsewhere, normal review and Copy. Independent review passed, 237 unit tests passed and lint reported zero errors. The Ear-enabled combined APK `app/build/daily-chatgpt-20261129/koscribe-daily-chatgpt.apk` has SHA-256 `712649A6F92B9476DEAB1D64561FA6599FDB7F9FD81ED79A554F8A919F0EBD77`.

Installed in place and verified its hash on the A35, with SwiftKey and the Ear Test grant preserved. When restored after the owned-editor preview test, its service was idle with zero writes, speech and translation on, and automatic Insert off. The planned acceptance of this earlier candidate was superseded by the corrected combined build and its two completed phone checks above. The November 28 APK is also archived. [Installed candidate](docs/DEVICE_TESTS.md#november-29--combined-daily-candidate-and-review-preview-builds).

## Optional Korean Ear Test handoff installed on the A35

The local `main` checkout now contains an opt-in, on-phone handoff for completed Korean sentences. KoScribe saves only the final edited result from actual speech in 요/반말 after confirmed manual Insert (ordinary and reviewed daily Karrot paths) or successful explicit Copy. EN, samples, cancellations, failures and uncertain Insert outcomes do not save. Copy after an uncertain Insert can save when its clipboard write succeeds. Saving defaults off and starts only after the signed Korean Ear Test app opens KoScribe's link screen and the user taps **Allow**. The KoScribe main screen and the same link screen offer **Stop saving**; this revokes the read grant and blocks provider reads. Existing saved rows remain private in KoScribe.

The November 28 daily restore APK is `app/build/ear-handoff-20261128/koscribe-daily.apk`, SHA-256 `8A4362951BE5CA25BA3D19737DA8687CC92F8C23A29E8CAFBFAE584F58EC4EAA`. It was installed in place on the A35 and its on-device hash matched. App UID `10380` and first-install time `2026-10-23 14:33:55` were preserved. Speech and translation were enabled, automatic Insert was off, the draft was `NONE`, KoScribe accessibility was enabled, and SwiftKey remained selected. With Andrew's explicit approval, the real KoScribe link screen's **Allow** was tapped; Ear Test then showed **Manage KoScribe connection** and a successful sync. Android reported a persisted read-only grant (`0x1`). Live dictation and Insert through this handoff remain for Andrew to use.

Build flags were `-PkoscribeStartupArm=REVIEW -PkoscribeSpeech=true -PkoscribeTranslation=true`, retaining the reviewed daily Karrot writer. Signing certificate SHA-256 `a02165d3f755d445fefb156ba1d7ce5b895ded557fffdb5db046bb267862e004` matches the previous daily archive. All 235 unit tests passed and lint reported zero errors. An emulator-only synthetic completion instrumentation test passed; the Ear Test bridge tester verified consent, persisted read-only access, bounded paging, deduplication and revocation.

The provider URI is `content://com.koscribe.prototype.eartranslations/sentences`. It returns only `_id` and `korean`, ordered by increasing `_id`, at most 100 rows. A reader uses selection `_id > ?`, one nonnegative decimal selection argument and no sort order. The exported consent action is `com.koscribe.prototype.action.LINK_EAR_TEST` with the default category; only `local.koreanear` signed by the known Ear Test certificate may call it for a result. On approval or reconnection it returns the URI in both result data and ClipData with read and persistable flags. The provider itself is unexported, grantable, read-only and checks both caller package/signature and the live saving preference.

## November 27 daily build on the A35

Before the November 28 handoff update, the A35 had the signed daily APK from source `005d4d2` on local `main`. Its installed SHA-256 was `2C619CCBE18279765E2A1C65DEE95CCE5E4C05102EFD11A68F059405281319C4`. The app reported speech and translation enabled, manual Insert enabled through REVIEW, and automatic Insert off. Both November 25 Korean prompt refinements were included. The build command was `.\gradlew.bat :app:assembleDebug -PkoscribeStartupArm=REVIEW -PkoscribeSpeech=true -PkoscribeTranslation=true`. Those flags selected daily Karrot handling. Use the original signer for in-place Android updates.

In a fresh empty Karrot DM, Andrew went straight from translation to Insert on the preceding trial build. The Korean appeared once and the panel closed. That daily build allowed one write per fresh draft. In one run in the signed editor, two fresh drafts confirmed with an uncertain field-switch case between them. For ordinary editors, the stable mid-text insertion preserved both sides. Changing field or moving the cursor during the final read stopped the write. All six A35 checks and 231 unit tests passed. [Daily device evidence and remaining coverage](docs/DEVICE_TESTS.md#november-27-daily-build-on-the-a35).

For a problem with Insert, open KoScribe → **Advanced & diagnostics** → **Refresh diagnostic codes**. The last eight taps are kept in memory with the route, first failing check, write request and outcome. These receipts contain no message text. After an uncertain write, inspect the destination before using Copy & close.

That previous daily APK is archived locally at `app/build/daily-20261127/koscribe-daily.apk`. Signed rollback copies are alongside it at `previous-daily.apk` (November 25) and `previous-karrot-test.apk` (the no-retap trial). The merged feature checkpoints `e6d3af9` and `97a81cf` are in main's history. The older unmerged Karrot experiment is preserved by GitHub tag `archive/2026-11-29/karrot-insertion`, which dereferences to `dc7f6a0`; its branch name was removed.

## Earlier daily builds

## First-person subjects in 반말, November 25

Andrew approved a 반말-only preference to leave the first-person subject implicit when the actor is clear and keep it when it carries emphasis or distinguishes who does which task. The independent review and all 163 unit tests passed.

The November 25 build was installed on the A35. SHA-256 `A4A741AEA32F6057A4A3EE40C50CDB9395CF389BEDD9422C8B51E9EBC629EDA2` verified. All five matched 반말 reruns succeeded. The four everyday cases left the first person implicit, including case 1, which used 나 in the baseline. The split-task case kept 내가 and produced the same wording as its baseline. The service ended idle with zero destination captures or commits. SwiftKey was verified and the helper was removed. The immediately previous signed APK is available at `app/build/pronoun-check-20261125/koscribe-pronoun-update.apk`.

## Recipient references in Korean, November 25

Andrew approved guidance to leave the recipient implicit when clear, rephrase when needed, use names and titles supplied for the recipient, and avoid 당신 for ordinary English second-person references. The 요 rule also avoids 너, 네, and 너의 as forms of address. Independent review and all 163 unit tests passed.

The recipient-reference build was installed on the A35 for this check. Its verified SHA-256 was `6E48C10DC484E01B36F619F85878C81A16F63275ABA293CA375149ECFD25E870`. The three follow-up examples all succeeded in 요, with the recipient implicit in every result. The run recorded zero destination captures or commits and ended with no pending draft. SwiftKey remains selected and the temporary helper was removed. The prior signed APK is available for rollback at `app/build/pronoun-check-20261125/original-daily.apk`.

Five 반말 baseline translations also succeeded on the recipient-reference build. KoScribe used explicit 나 in one of four everyday cases and omitted the first-person subject in the other three. It used 내가 in the separate split-task case. The requested baseline used the owned editor and ended idle with zero destination captures or commits.

## Korean translation wording check, November 25

Seven separate 요 translations ran on the hash-verified daily APK with the current prompt and gpt-6-luna at xhigh. All seven requests succeeded. The first four results omitted 당신. Two of the three follow-up results used it, reproducing the wording Andrew reported. The test used the owned Test message screen, made zero destination captures and commits, and ended with no pending draft. The temporary helper was removed.

## November 17 daily build source

Main contains the app and build source for the verified November 17 Android 17 daily APK. The build source checkpoint is the Android 17 correction at `1594a00`. The source tree at `1c20a15` adds the KakaoTalk result in the project notes. The A35 ran that APK until the November 25 prompt update. Its SHA-256 was `A6B10E5F9FDABD0AE8B9C4F07820367048CB2F28A9D0639B7B5E3C47E192F23B`. No phone installation is needed for the source promotion. On November 22, the rebuild from main passed all 163 unit tests and matched every payload entry in the archived signed APK. [Daily build acceptance](docs/DEVICE_TESTS.md).

The November 22 rebuild used the REVIEW, speech and translation flags with the original signer. The archived daily APK is `correction-live-review-verified-signer.apk` in the insertion-regression worktree's ignored `app/build/insertion-regression-20261117/` directory.

Routine session sync uses `main`. The [November 21 Karrot handoff](https://github.com/drew345/KoScribe/blob/a634e8d64890feaf9f56e56387cd52979b18dc4b/PROGRESS.md) is the starting point for the November 27 measurements above.

**Investigation paused at Andrew’s request, November 21.** The connected A35 already had the verified November 17 Android 17 daily build, with speech, translation and SwiftKey active. The test helper was absent and KoScribe had no pending draft. The Instagram comment field tap worked on this build. Two experimental Karrot insertions delivered the phrase once each, with destination confirmation still unresolved. Handoff `a634e8d` on `codex/karrot-android17` records the next signed-editor comparison if Andrew asks to resume.

**Karrot DM, November 21.** SwiftKey stayed visible in Andrew’s test. Direct Insert and Insert after tapping the DM field again both stopped at editor verification. KoScribe made zero additional write requests. See `ef412e0` on `codex/karrot-android17`.

**Instagram comment workaround verified on the daily build.** After English review, tap the same comment field so SwiftKey reappears, then tap Insert once. Andrew saw one copy in the unsent comment and KoScribe confirmed a single commit. See `872b398` on `codex/karrot-android17`.

**Instagram, November 21 (user report).** Andrew confirmed direct-message insertion worked. Insertion into a comment under someone else’s post failed in his test. In the completed no-write comparison the DM retained a recognizable field after review. Both post-comment runs lost input focus, and tapping the same comment field once restored recognition with the caret at zero. The verified daily APK is back on the A35. See `b44e68d` in the Android 17 worktree.

**November 21 signed-editor comparison completed.** One write reached the original field in each case. KoScribe stopped on the same node-identity check when the original field changed its virtual node and when a different lookalike took focus. The later input-session generation changed only in the genuine switch. The daily APK and SwiftKey were verified after restoration. The measured record is `31d34fc` in the Android 17 investigation worktree.

**November 21 morning handoff.** Resume in `C:\AI\Codex\Worktrees\KoScribe-karrot-android17`, branch `codex/karrot-android17`. The top of that worktree's `PROGRESS.md` contains the restart prompt for the paired signed-editor comparison. Handoff commit `6776c6b`.

**Second unsent Karrot trial.** Andrew saw the phrase appear exactly once again. KoScribe made one write and received a readback at 46 ms. At 62 ms the focused accessibility node no longer matched the captured field during a text-change notification. KoScribe stopped before confirming the text or caret. The daily build was restored and verified with SwiftKey selected. The investigation worktree records the receipt and proposed signed-editor comparison at `784bf91`.

**November 20 confirmation diagnostic passed.** The A35's signed editor applied the exact draft once. KoScribe identified the deliberately changed accessibility class at 55 ms, before the first post-insertion text-read call. It retained the draft, stopped after one commit, and the daily build was restored and verified. The original Karrot failure's precise cause is still open. The investigation worktree records the result at `355dbfa`.

**November 20 real Karrot insertion succeeded.** On the Android 17 A35 with SwiftKey, Andrew saw the exact fixed Korean phrase appear once after tapping Insert once in a fresh DM. He cleared the unsent draft with Backspace. KoScribe recorded one commit and stopped 88 ms later when it could no longer verify field identity. The daily build was restored and verified. The experiment and receipt are in the Android 17 investigation worktree at `1f0c852` and `d14af32`. The signed-editor confirmation result appears above.

**November 20 signed-editor checks.** On the Android 17 A35, KoScribe preserved selected text, refused a field that changed after the first read, and kept the draft after an acknowledged write had no visible effect. The daily build was restored and verified. Four of the original five cases have passed. A cleared field with a late text-change notification stays blocked. The Android 17 worktree records the results at `29c4e7a`.

**November 20 real Karrot check.** With SwiftKey selected, KoScribe
recognized the same focused field and input session in Andrew's Karrot DM.
Two reads returned empty at local zero, corroborated by the session's initial
cursor at zero. There were zero commit requests. The daily APK was restored
and verified. The active worktree records the result at `bdb6204`.

One guarded manual Insert passed on
the Android 17 A35 in the untouched signed test editor. The saved Korean
draft appeared exactly once with the caret at its end. SwiftKey remained
selected and KoScribe confirmed via a current-session keyboard callback.
The single action is complete. The daily build was restored and hash-verified,
the test helper was removed, and the service was idle. The active worktree
`C:/AI/Codex/Worktrees/KoScribe-karrot-android17` holds the receipt and
device state. Insertion in real Karrot and the previously blocked cleared
field remain open.

## Android 17 Insert correction

The all-app refusal was reproduced in the controlled editor and traced to
Android17 adding an accessibility suggestion flag to EditorInfo while the node
retains its original type. The narrow compatibility correction is on
`codex/insertion-regression`, checkpoint `1594a00726d27c3557e4c44a69ddcf0dd71387c3`.
See [its current state and evidence](https://github.com/drew345/KoScribe/blob/codex/insertion-regression/PROGRESS.md).

The November 17 correction's normal speech/translation APK was installed and hash-verified:
`A6B10E5F9FDABD0AE8B9C4F07820367048CB2F28A9D0639B7B5E3C47E192F23B`.
Controlled insertion/preservation/refusal/terminality checks passed; both app
variants passed163 unit tests. SwiftKey and app data are preserved, original
signer verified, test helper removed. Andrew subsequently confirmed Insert
worked in KakaoTalk. Other apps remain unconfirmed after this update; no
agent-operated real-app trial was run. This was not a computer handoff.

The correction was first tested on `codex/insertion-regression` and is now on
main. The [original build and acceptance handoff](https://github.com/drew345/KoScribe/blob/1c20a15d067f16f61798b17eb4945a6ad25951a4/PROGRESS.md)
records the configuration and earlier test history.

On November 19 Andrew requested the Karrot compatibility port and the five
remaining owned-editor checks. The local worktree
`C:/AI/Codex/Worktrees/KoScribe-karrot-android17` has the reviewed Android 17
experiment at `b6ce076` on `codex/karrot-android17`. All 186 unit tests passed.
With the revised November 19 test helper, the hidden-selection case passed,
including the retained result and one write. The cleared-field case stopped
before Insert because a text or selection change remained unresolved. Three
cases are unrun. A subsequent no-write replay caught a text-change notification
arriving after the zero-caret callback and blocking Insert in one of three
owned-editor runs. The callback resolved it in the other two. A further
no-write comparison correctly detected a character left in the field with
the cursor at zero. A genuine edit undone before sampling also read as empty.
The normal November 17 APK was restored and verified. The experiment
worktree's `docs/DEVICE_TESTS.md` records the measurements and their limits.
Instagram and automatic insertion remain
separate follow-ups in the [standing proposal](CHANGES_PROPOSED_FOR_LATER.md).

## Historical November 6 checkout and paused Karrot work

On November 6 Andrew returned the laptop to `main` while preserving the unfinished
debugging work. At that point main's source was older than the installed
editable-Korean MVP. Use the daily build and restart references at the top of
this file for the current baseline.

- **Preserved work:** `codex/karrot-insertion`, checkpoint
  `dc7f6a02e73b67bc783f56331910bcc3cbb95512`, verified on GitHub before switching.
  The authoritative development handoff, evidence, and exact resume order are
  in [that checkpoint's PROGRESS.md](https://github.com/drew345/KoScribe/blob/dc7f6a02e73b67bc783f56331910bcc3cbb95512/PROGRESS.md).
  Locally, read it with `git show codex/karrot-insertion:PROGRESS.md`.
- **Paused goal:** explicit manual Insert into Karrot from editable Korean,
  preserving SwiftKey, existing text, one commit, terminal uncertainty, and
  no Send. The final owned-editor positive check passed; five owned-editor
  acceptance checks remain before separately reviewed Karrot testing.
  Karrot insertion has not been accepted. Automatic-after-English work remains
  deferred. This checkout change does not resume the goal.
- **Phone baseline:** the last verified restore on November 6 was the normal
  editable-Korean MVP, SHA-256
  `3FE8BE0FF5AFD51908177D81F6AF652FB6EB0C34A85CD68825731E16DA3D33EA`,
  saved locally at
  `app/build/manual-korean-result-20261105/manual-korean-translation-v1.apk`.
  Its app checkpoint is `d40cd21`, with acceptance recorded at `9aee9cf`, both
  preserved on the debugging branch. Switching Git branches does not change
  the installed app. No fresh phone inspection was made for this housekeeping.
- **Later continuation:** the Android 17 investigation continued on
  `codex/karrot-android17`. Its November 21 handoff above supersedes the original
  November 6 resume plan.
- **Sync handoff:** the original November 6 End receipt named
  `codex/karrot-insertion`. The current published CodexSync receipt determines
  which branch to receive. A successful End from this checkout records `main`.

## Historical main status (October 31)

Updated: 2026-10-31 (Asia/Seoul).

**Native design upgrade installed, 2026-10-31:** Andrew approved installing the
comparison design and replacing the visible Phase 1 name. Sol/xhigh implemented
the rounded-square Spoken K bubble and launcher icon, compact three-mode/result
controls, Quiet pulse recording panel, English review, and launcher. The app and
accessibility-service labels are now `KoScribe`; `applicationId` and signing are
unchanged, with version 0.2 (code 2). Astra/xhigh cleared the app diff after a
Move-drag fix and separately cleared updated smoke selectors. The translation-
enabled build passed 90 unit tests, lint (0 errors), and assembly; its signer
matches the prior installed build. A35 screenshot-safe sample checks at font
scale 1.15 showed the bubble, mode buttons, Stop/Cancel, English review, and
result Insert/Copy/Cancel visible; Move tap repositioned the result. The first
review layout left a large blank gap, so Sol moved the transcript card next to
the fixed action dock and Astra cleared that source change. The follow-up A35
sample check showed the card directly above Confirm/Cancel and SwiftKey, and
Cancel returned to the owned empty editor. Temporary screenshots were removed.
The **secure speech/translation APK** with the final spacing change is saved at
`app/build/design-install/KoScribe-0.2-translation-final.apk`, SHA-256
`D266E911F443B896C33E49DFCE9EDBA5705F50D1E4515956CF045DEB59DAD234`.
The installed `/data/app` APK has that exact hash. Its reviewed flags are
`STARTUP_EXPERIMENT_ARM=REVIEW`, speech=true, translation=true, and
visual/auto/Karrot probes=false.
Android reports package version 0.2, the same app-data inode, active KoScribe
service, and SwiftKey selected. The key was not accessed. The separate
`com.koscribe.smoke` test launcher and hidden `com.koscribe.prototype.test`
instrumentation package were removed; only the main KoScribe package remains.
No real-app insertion, speech API request, or Send was used in this design check.
Ordinary `app/build/outputs/apk/debug/app-debug.apk` was rebuilt with all
feature/test flags OFF; use the saved final APK for a live reinstall. The
source/memory checkpoint preceding this final acceptance is on private GitHub
at `d43bb24`.

**Visual audit and design review, 2026-10-31:** Andrew requested screenshots of
the app flow and a visual comparison website. Nine accepted screenshots of the
owned synthetic flow were captured using a temporary screenshot-safe sample
build; the protected live surfaces were not captured. The reviewed live
recording-indicator v2 APK was
restored in place, with speech/translation on, auto/Karrot probes off, and
SwiftKey selected. One fixed sample was inserted only into the owned test
editor, with a confirmed commit, no Send, and the small bubble still available.
The evidence and deferred redesign proposals are in
[the visual audit](docs/design/UX_AUDIT_2026-10-31.md) and
[the standing checklist](CHANGES_PROPOSED_FOR_LATER.md). The
[owner-private comparison site](https://koscribe-design-review.user78395.chatgpt.site)
was revised after Andrew's feedback. It now opens on the accurate current
Spoken K bubble and compares three directions across five daily flow stages;
the launcher/app home is separate. The proposed bubble is a rounded square,
mode and review panels are simpler, and the result has a Move handle and no
unsettled Korean preview. Hide/Close behavior is explained. The Site uses the
approved native foreground asset and otherwise HTML reconstructions; it is not
the Android app. Reviewed Site source `2f38f8bcf2222355209790bf5885519ce41e2d66`
deployed owner-private on October31. The native implementation status and
remaining phone check are recorded above.

**Previous baseline build:** reviewed recording indicator v2, SHA-256
`159E2452C057E49A96751D5D277DE2704FB7719A12B0B2ABE40669B9659C538E`,
saved at `app/build/recording-indicator/TRANSLATION-recording-indicator-v2.apk`.
It adds a mode-labelled recording banner, elapsed timer and decorative 11-bar
pulse only after microphone proof. The long panel disclosure was removed; the
launcher retains the audio-to-OpenAI/no-storage disclosure. Sol/xhigh implemented
and Astra/xhigh independently cleared both versions. All 90 unit tests, a fresh
lint run (0 errors), and the translation-enabled REVIEW build passed; the APK
uses the same signing certificate as the prior installed build. Speech and
translation remain enabled; automatic insertion and Karrot probes remain off.
On the A35 owned Test message screen, Andrew confirmed the first 3-bar version
recorded/animated and Cancel worked, but its bars were too small. The 11-bar
revision also recorded/animated, kept Stop and Cancel visible, and cancelled
without insertion. He found its decorative bars too large, but chose to keep
this version while considering a better indicator during use. Own diagnostic
trace: recording proof1, USER_CANCELLED, draft NONE, commit0, cleanup false.
No speech API, translation, insertion or real-app behavior was exercised by
these visual checks. Further indicator refinement is on the later list.

Andrew asked whether MORLUTO's REA can help study Wispr Flow. Public-source
review is recorded in docs/RESEARCH.md: REA can
statically inspect Android APKs, but Wispr's terms restrict decompilation to
access its proprietary code/algorithms. No REA installation or Wispr APK access
occurred. Wispr's public Play listing identifies the accessibility input
connection, and its setup guide acknowledges clipboard fallback when insertion
fails. Continue with public/observable comparison before considering any APK
analysis. The no-read Karrot diagnostic has now run; regular BAA162DD is again
the verified installed phone build.

## Current state

On 2026-10-29 Andrew requested work on Karrot/Instagram editor compatibility,
then prioritized checking whether reselecting the Karrot field helps. He clarified
that Instagram comments first refused verification, then succeeded after he tapped
the field again; this is user-reported, not a new diagnostic attribution. Own
process trace showed INPUT_NOT_STARTED followed by one confirmed commit, without
an app identifier. Karrot same-node metadata was unchanged after refresh: focused
and editable false, input type zero, matching package/window. Andrew's manual
empty-field Insert was refused before writing, and refused again after he tapped
the field. Draft cleared; no Karrot commits. A separately opted-in service probe
found a stable input connection and safe text type, matching root/node, absent
field ID, present autofill ID and unknown node selection; node focus/editable/type
stayed invalid. That observation does not prove insertion eligibility. The tested
live app BAA162DD was restored after the metadata test. A separately reviewed
and tested empty-connection diagnostic 6C902906 was temporarily installed
with speech/translation enabled; Andrew approved one local read from a Karrot
field he confirmed empty. USB later reconnected, and the one-shot request
returned `INTERRUPTED`, without a usable cursor result. The categorical status
does not establish whether the worker made its local read before interruption;
do not retry under the one-read authorization. The regular live build BAA162DD
was restored in place afterward; its service reports speech/translation true,
automatic insertion false, no draft or pending overlay cleanup. SwiftKey remains
selected. Karrot Insert remains unsupported on the measured path; preserve the
insertion guards and offer Copy & close as recovery. Astra/ultra source analysis
identified the broad callback interruption paths; it could not identify which
one occurred. A separate hard no-read, debug-only cause/phase probe was
implemented by Sol/xhigh and independently cleared by Astra/xhigh. All 84 unit
tests and app lint passed; candidate APK 649F03BD (speech/translation true,
auto and prior content-read probe false) is saved under app/build/editor-compat.
Its signature matches the regular APK. After Andrew reconnected and prepared
the Karrot field, the candidate was installed in place while KoScribe was idle.
Its old content-read probe was disabled. The sole no-read check returned
`WOULD_READ SOURCE=NONE PHASE=SECOND_YIELD_WOULD_READ`: Karrot's input/root/node
metadata stayed stable through the pre-read boundary on that attempt. This
does not establish caret/content or safe insertion, and it does not explain the
earlier interrupted read. No editor content was read or written. BAA162DD was
then restored in place; service PID20869 reports draft NONE, speech/translation
true, automatic insertion false, cleanup false. SwiftKey remains selected.
Andrew then reported that Wispr Flow directly inserted an unsent test into
Karrot on the same phone. This is user-observed behavior, not evidence of
Wispr's specific internal method. It makes a Karrot-specific KoScribe adapter
worth investigating, while the existing safety checks remain in force. An
independent Astra/ultra architecture review concluded that a Karrot-specific
manual adapter is plausible only with fresh input-connection caret/context
evidence through capture, precommit and postcommit. `autofillId` alone may
identify a virtual-editor container, not a field. The earlier one-read approval
was consumed. Sol/xhigh added fixed interruption/phase/call-stage telemetry to
the existing opt-in one-read diagnostic; Astra/xhigh reviewed it CLEAR after one
attribution correction. All 90 unit tests and app lint pass. Signed candidate
APK 5CFDBD64 is saved under app/build/editor-compat, with speech/translation
true, automatic/no-read probes false and the one-read probe true. Andrew gave a
fresh approval. The first run, after deleting the old Wispr test, refused
`INITIAL_SELECTION_INVALID` at preflight with `CALL_NOT_STARTED`; no text read.
Android documents EditorInfo's initial selection as the value when input began,
so a stale starting value after deletion is plausible, not measured. After a
fresh chat open, the sole actual read returned `OFFSET_UNKNOWN` with
`CALL_RETURNED` and `SOURCE=NONE`: the returned sample was empty, but Android
reported no absolute text offset. No text was logged/uploaded and no write or
Send occurred. This consumes the approved local read. It does not establish
the caret position or safe insertion; do not weaken Insert on this evidence.
Regular BAA162DD was restored in place; service PID11417 reports speech and
translation true, auto false, draft NONE, cleanup false, and SwiftKey remains
selected. Ordinary debug/release output flags remain OFF/all false. A future
Karrot-specific adapter would need relative caret/context and exact
postcommit evidence despite an unknown offset, with owned-fixture tests before
any separate real-app insertion approval. Copy & close remains the recovery.

Andrew is now trying the installed MVP and will bring immediate fixes back as
needed. Later proposals and unfinished acceptance work are tracked in
[Changes proposed for later](CHANGES_PROPOSED_FOR_LATER.md), including the supplied
Wispr notification image and its documented/inferred meaning. No new runtime
work or phone tests are started by that list.

Latest MVP feedback: KoScribe would not paste into Instagram comments, although
Instagram DMs work. Cause and ordinary clipboard Paste are unverified; recorded
for later in the compatibility item. Earlier feedback: English transcription missed “Dangun pay” and “Twosome cafe”.
Custom vocabulary/correction rules are recorded as deferred item 10 in that list;
the user's exact example spellings are retained pending future implementation.

**Selected stylized K installed and phone-tested; live speech/translation enabled.**
Andrew selected the middle concept, Spoken K. Service 95ECC800 retains the
56×48 dp native Button/tap/drag behavior and uses the selected original graphite
mark on an 80% opaque light gray body. Source/foreground asset and independent
Astra/xhigh review are recorded in docs/design/floating-button and DEVICE_TESTS.
Build/all 78 units/signatures passed; app/smoke lint 0 errors (34/4 warnings).
Installed `app/build/floating-k/TRANSLATION-stylized-k-v1.apk`, SHA BAA162DD,
PID22160: secure REVIEW, speech/translation=true, automatic/visual=false.
Normal voice was never replaced by a sample build in this icon update; key/data
preserved. Default debug/release outputs restored and verified OFF/allfalse.

Focused owned-fixture icon test PASSED in 4.510s: open modes, Close, drag and restore,
empty editor/SwiftKey maintained and proof/capture/commit counters unchanged at 0.
Only the installed drawable was rendered/exported for visual QA; no screen image,
recording, API call, clipboard operation or insertion. Initial case-sensitive
test failed finding Close; corrected helper 3EDA81BC independently reviewed.
Standalone service dumps intermittently time out (also before icon update);
this cause remains undiagnosed, not fixed by the matcher correction. The passing
test read idle draftNONE/counters0 internally; final AppOps still shows only the
prior stopped 4.716s recording. SwiftKey unchanged. Phone work is finished.

**Earlier October26 MVP acceptance remains the behavior baseline.**
Andrew explicitly selected manual Insert plus Copy & close and deferred automatic
insertion. Completion now closes only the result panel and keeps collapsed Ko
available while SwiftKey is open. Explicit Hide/keyboard visibility and all Insert
safeguards remain. Final service AF6DC0A4 has only completion-collapse and clearer
Copy recovery wording changes; no click-rearm policy/event subscription remains.
Astra/xhigh source/test review CLEAR; build/all78 units/signatures/lint0 errors
passed. Both owned Insert-once and Copy cases passed with continuous SwiftKey,
collapsed Ko and mode-panel reuse, without another recording/write/keyboard cycle.

Previous real speech/translation MVP: TRANSLATION-persistent-ko-v3 SHA EA8D45E0,
PID22101 (superseded by the icon update above). Andrew's actual speech→EN review→Copy & close Karrot check PASSED:
words matched and Ko stayed available. Own proof1/COPIED, draftNONE/cleanupfalse,
capture/commit0, automatic=false, speech/translation=true, stopped mic4.716s,
idle READY/IMEvisible/wanted/shown and suppressionfalse corroborate the report.
No new Karrot Insert or Send occurred. Key/data preserved. Default debug/release
outputs restored/verified OFF/allfalse. Phone actions are finished.

Karrot bounded diagnosis is complete for this MVP. Before updating, saved manual
process27092 retained NODE_EDITOR_MISMATCH refusals, followed later by successful
EN insertion in an unattributed app. User prepared empty Karrot/SwiftKey; exact
metadata-only probe found matching root/node package+window, but focused=false,
editable=false,inputType0/resource absent. No text/history/UI action was read or
performed. This is incompatible with current guarded Insert. Keep Karrot on
Copy & close/manual Paste; do not weaken Insert or start a custom adapter now.
New refusal wording points to that recovery. Key/data untouched.

The abandoned click-rearm candidate passed owned tests but failed Andrew's manual
Karrot reuse check, motivating the selected persistent-Ko behavior. Its temporary
sample/live APKs remain ignored artifacts only. Do not reinstall them as current.
Automatic insertion stays false throughout. No automatic continuity work.
Selected artwork/provenance is now saved in `docs/design/floating-button/`;
native foreground is `app/src/main/res/drawable-nodpi/ko_spoken_k.png`.
The three previews and display order remain recorded in the October26 session
history; Spoken K is the selected design, not a pending decision.

October25 checkpoint (historical): restored manual v2, PID27092 idle and mic off.
Automatic insertion remained unproven/default-OFF. Paired occlusion is documented
as a proposal, with no code written. A Korean preview remains optional and is not
part of the two current requested fixes. Earlier evidence follows.

Andrew now explicitly authorized the one-button Translate & insert experiment,
with manual fallback when original field/cursor cannot be verified. He accepted
test mode first. Root uses AstraUltra architecture analysis, Sol6/xhigh policy
and service integration, then independent Astra/xhigh review before build/device.
New opt-in AUTO_INSERT candidate preserves v2/manual behavior, allows automatic
eligibility only in the owned smoke fixture initially, and retain no old write
transaction. Read-only intent begins at deliberate mode click; only verified
return permits a fresh guarded transaction. External apps stay manual. Source is independently
cleared by Astra/xhigh, including the pending-key Hide/Close cleanup race fix and
manual fallback. Build/all77 units/signatures passed; lint0errors with app35/smoke3
warnings. API-free AUTO-sample-v1 and smoke-auto-v1 are installed, data preserved;
ordinary debug/release restored OFF with all booleansfalse. First exact empty
test stopped at FIXTURE_NOT_FOCUSED during setup, before mode selection. Own
PID32396 still has all counters0/draftNONE/cleanupfalse and mic stopped, SwiftKey
unchanged. No automatic behavior was exercised. New harness required exact node
caret0 where old working helper checked focus/text only. Reviewed smoke-only
correction EDBDEFA4 built/signed/installed as smoke-auto-v2; it accepts -1/-1 only
with refreshed owned node and direct owned EditText empty/focused/caret0 proof.
The rerun reached capture/recording/review: originalcaptured1/proof1, then terminal
FALLBACK REVIEW_WINDOW_UNVERIFIED before any accepted own-input-start callback.
Attempts/captures/commits0, draft cancelled by harness cleanup, mic ended582ms.
Diagnostic-only v2 was independently cleared, built (all77 units; lint0 errors),
signed and installed. The same empty run again fell back before any write.
Its fixed-code trace proves the local focused review window/editor existed while
accessibility reported no focused application window and no registered review
window; the input generation was still original. This is a startup readiness
ordering failure, not evidence of a changed destination. PID9446: proof1,
originalcaptured1/fallback1, attempts/captures/commits0, draftNONE/cleanupfalse;
mic ended517ms. The bounded readiness fix was independently cleared and built;
all78 units/signature passed, lint0 errors/35 warnings. Installed v3 SHA619C9241.
Fresh empty run reaches AUTO_REVIEW_ENTRY_WAIT, then a separate terminal
UNEXPECTED_WINDOW_CHANGE before own-input/ready proof. PID13306: proof1/intent1/
fallback1; attempts/captures/commits0, draftNONE/cleanupfalse; mic ended525ms.
Diagnostic-only v4 source58C392A9 was cleared, built and installed (SHA79F9B730).
The next empty run identified ORIGINAL WINDOWS_CHANGE_REMOVED (mask2), 20ms
into entry wait, while the expected own review was present and uniquely focused.
PID16450: proof1/intent1/fallback1, no attempts/captures/commits, draftNONE and
mic575ms stopped. Next is an exact opt-in NON-INSERTING fixture lifecycle trace
through review/Cancel/return, checking whether original window/root/node identity
survives. Product guards stay unchanged. No automatic insertion has passed yet.
Checkpoint d9364ba is pushed to verified private origin/main. Dedicated lifecycle
test C6214251 is independently cleared, smoke build/signature/lint0 errors passed,
and smoke-lifecycle-v3 installed (SHA7631FD3D). Product v4 is unchanged. Andrew
unlocked the phone; the lifecycle run reached review and Cancel, then stopped at
FOREIGN_FOCUSED_APPLICATION before return evidence. During review the exact direct
Activity/editor/token stayed attached/empty/caret0 with all lifecycle deltas0,
while original accessibility window/root/node were absent. Same review owner
passed pre-Cancel checks. No writes; PID16450 proof2/intent2/fallback2, draftNONE,
mic555ms stopped. Harness currently conflates null root/package metadata with
foreign application. Test-only correction will distinguish bounded not-ready
from an explicit foreign package; this suspected cause is not yet measured.
Corrected smoke CB282F6F built/signed/installed as smoke-lifecycle-v4 (SHAD2A1FB5D).
The same Cancel-only lifecycle case now PASSED: original accessibility window/
root/node and direct Activity/editor/token returned identically, empty/caret0,
create/attach/detach deltas0, at first return and300ms settled. One exact REMOVED2
and ADDED1 pair observed; return192ms after Cancel (observer timing). Product
PID16450 proof3/intent3/fallback3, no attempts/captures/commits, draftNONE/cleanupfalse,
mic497ms stopped, SwiftKey unchanged. This supports a narrow paired occlusion
protocol, not automatic insertion acceptance. AstraUltra's proposal is documented;
Sol service/policy agents stopped without implementing it at Andrew's request.
Older v2 baseline details follow; prior priority uncertainty is superseded.

Andrew resumed on October25 from clean checkpoint619f132 and explicitly started
Phase3 요/반말 translation. Bounded Phase2 remains accepted; saved secure v5 is
preserved. Two Sol6/xhigh agents implemented the client and UI/state flow;
independent Astra/xhigh source review is CLEAR. Root owns build/device/docs/Git.
Current official documentation verifies gpt-6-luna/xhigh and Responses structured
output; first actual translation now verifies account access. Preserve the live key.
See docs/PHASE3.md for the candidate contract and acceptance plan. Candidate build,
all64 unit tests and signature passed; lint has zero errors/42 warnings. Saved
`app/build/translation/TRANSLATION-v1.apk`, SHA-256
`810D9564F5D169E69E08C5617FE5F14FCE94189AE71280C9252FFC8CEEB4BF18`.
Explicit flags REVIEW/SPEECH=true/TRANSLATION=true/VISUAL=false. Ordinary debug
and release flags were restored/verified OFF/false. Andrew connected/unlocked the
phone and approved debugging. In-place installation succeeded. The first new
service dump timed out; one later check of the same process11530 was responsive,
with all translation/proof/capture/commit counters0, draftNONE, cleanupfalse and
microphone stopped. No restart/toggle was needed. SwiftKey is unchanged.
First deliberate 요 test PASSED in the owned Test message screen: Andrew reported correct Korean after editing
two to three blue notebooks. Same process11530: proof1, translation1/1/0/0,
capture1/commit1/CONFIRMED, REVIEW_COMPLETED, draftNONE/cleanupfalse, hostgone and
suppressed. Mic stopped, SwiftKey unchanged. Stop-to-review-created1761ms;
translation job-to-callback3034ms; usage input194/cached0/output105/reasoning77.
User reported Confirm & translate below the visible screen with SwiftKey and
no Korean visible before Insert. Sol fixed pinned review actions; Astra cleared
the final source. Andrew then questioned whether a preview was useful and
preferred exploring a single Translate & insert action. The unshipped preview
patch was reverted; service/insertion logic is unchanged. Andrew initially chose
translation tests first, then said he is reconsidering the priority because the
field/cursor is already selected when the bubble appears. Do not treat that
priority as settled. Root explained that visibility does not retain/verify the
original destination through recording/review. A future one-button
path needs verified intended-destination return and manual fallback; it cannot
simply call Insert on whatever field appears. The button fix (useful for either
direction) passed build/all64 units/signature, lint0errors/36warnings. ReviewActivity
SHA9F05E2C2; saved and installed `app/build/translation/TRANSLATION-actions-v2.apk`,
SHA-256 `EEE3459902AFF0AE7F15B230D661C5E527AF4BA339ECF6507216761BD78FEEA8`.
Default/release flags restored/verified OFF/false; in-place install preserves data.
New process16745 responds idle: proof/translation/capture/commit counters0,
draftNONE/cleanupfalse, stopped mic and SwiftKey unchanged. No new recording.
Actual SwiftKey review-button visibility is pending. Distinct 반말/action visibility is ready as
the next test if translation-first proceeds. Translation cancellation/error recovery,
반말 and broader quality remain. This historical manual baseline is preserved;
the current automatic experiment is described above.

Andrew resumed work on October 25 from the clean night checkpoint0b0889a.
USB debugging was initially unauthorized; Andrew approved it and the
connection now works. Three own service dumps timed out, including after a user
accessibility toggle. Root verified exact own PID/UID and sent one SIGTERM,
without force-stop, uninstall, data clearing or key access. Own MainActivity
reopened; after a second user off/on toggle, a fresh process responded normally.
Idle baseline: NOT_CAPTURED, proof/captures/commits0, draftNONE/cleanupfalse,
mic stopped, SwiftKey selected. Timeout cause is unknown; retain this lifecycle
incident as a limitation, not a diagnosed/fixed code bug. That recovery involved
no code/build changes; the later diagnostic update is described below.

The offline trial could not start: with Wi-Fi/mobile data off, SwiftKey and Wispr
appeared but Ko did not. One manual keyboard hide/reopen also left Ko absent.
Own service remains responsive/idle with proof/captures/commits0 and microphone
inactive; no recording or API request started. Andrew was told to restore normal
connectivity. Source review finds no network dependency in idle visibility, but
v4 diagnostics could not distinguish a visibility refusal from failed layout.
Sol/xhigh added cached, content-free visibility/render reason diagnostics;
Astra/xhigh cleared the corrected source. Build/signature, all53 units and lint
(zero errors/37 warnings) passed. Installed secure diagnostic v5 with app data
preserved; ordinary/release outputs restored OFF/visualfalse/SPEECHfalse.
First v5 snapshot: FOCUSED_APP_COUNT, inputStarts1, no suppression/host/render,
zero recording/capture/commit counts. At that point system window metadata reported
a focused TYPE_SYSTEM window; this explains this snapshot, not necessarily the
earlier symptom. Andrew now reports Ko appeared after returning to Test message.
The controlled offline test now PASSED on v5: user reported the network error;
own proof0->1, RESELECT_CANCELLED and RESELECT_ENDED_SPEECH_NETWORK, draftNONE,
captures/commits0, cleanupfalse; microphone ended4.858s. SwiftKey unchanged.
The new cached snapshot is READY/IME visible with the bubble attached and shown,
renderVISIBLE. This verifies current offline visibility, not an original-cause fix.
Astra/xhigh accepted both parts of the recovery check. After restoring normal
connectivity, Andrew recorded a distinct new sentence, saw correct English review,
then cancelled; cursor returned and the field remained unchanged. Own proof1->2,
REVIEW_CANCELLED/REVIEW_ENDED_USER_CANCELLED, draftNONE/captures0/commits0,
cleanupfalse; mic ended5.048s, SwiftKey unchanged, bubble READY/shown.
These microphone figures are recording duration, not API latency.
Do not repeat service restarts or weaken eligibility checks. Keep the saved key
intact. Together with the earlier real ASR/edit/Insert, control, setup and source/
unit evidence, this meets the bounded Phase2 gate. Do not repeat passed tests
without new evidence. Earlier readiness cause and broader lifecycle remain open.

The approved postcommit confirmation change is implemented, independently
reviewed, and passed seven separate synthetic phone checks on secure3AA18446.
Exact composed results confirm and dismiss; wrong composed results remain
terminally uncertain. Middle preservation, Korean insertion, selection refusal,
edited-Korean cancellation, and unchanged-commit uncertainty all passed. Forty
unit tests passed; lints have zero errors. Manual empty-field Korean insertion
now passed in Kakao self-chat, Google Messages and Instagram. The bounded Phase1
feasibility gate is met from combined device/unit/source evidence. Phase 2's
first real EN transcription -> review -> Cancel and real speech -> SwiftKey edit
-> guarded insertion/dismissal tests now passed. The clipped Stop fix also passed
manual visibility and active-recording Cancel on controls v4: both buttons fully
visible, no review or text change, microphone stopped. Korean translation remains
unimplemented; Phase2's offline failure and fresh online recovery both passed.

Andrew's newly approved one-attempt Kakao trial PASSED and is now complete.
He reported the exact expected Korean sample appeared and remained unsent,
replying that the flow worked exactly as instructed (including dismissal).
Own baseline proof7/captures6/commits5 -> proof8/captures7/commits6, CONFIRMED,
REVIEW_COMPLETED, draftNONE/cleanupfalse, microphone ended5.450s. SwiftKey remains
selected. This verifies one empty self-chat flow, not other apps or every editor
state. No agent conversation read or phone mutation occurred after his report.
Andrew was told he can remove the unsent Kakao sample manually. No more synthetic
composition diagnosis is needed unless new evidence fails. He approved one
manual unsent sample insertion per Google Messages and Instagram. Google
Messages PASSED: user reported insertion and flow as expected; proof9/captures8/
commits7, CONFIRMED, draftNONE/cleanupfalse, mic ended5.100s, SwiftKey selected.
He described addressing himself; whether he personally sent it is unspecified.
No automated Send occurred. Instagram also PASSED: user reported expected Korean
in the proper DM field and the flow worked perfectly; own proof10/captures9/
commits8, CONFIRMED, draftNONE/cleanupfalse, mic ended3.087s, SwiftKey selected.
Both one-attempt scopes are consumed. Real speech testing uses our synthetic editor.

Astra/xhigh reassessed the remaining gate and withdrew an unnecessary proposal
for another target-change fixture. Earlier REVIEW device tests exercised window/
focus termination without retry; current guard units passed and source retains
event/input invalidation and same-target/host checks before confirmation. All
three app checks now passed, satisfying the bounded Phase1 decision. Actual same-view
conversation switch-back, broad geometry/lifecycle, and daily-use reliability
remain limitations/future tests, not silently claimed passes or new ASR blockers.

## Active Phase 2 work

Sol6/xhigh implemented credential UI/storage and EN speech integration;
Astra/xhigh independently reviewed security, cleanup and final source. Root alone
builds/tests/operates the phone. Speech is opt-in debug `koscribeSpeech=true`,
requiring REVIEW and visualfalse; release and ordinary defaults remain OFF.
The saved sample baseline is preserved. Andrew confirmed private on-phone key
entry and DeveloperStuff backup on October 24. No key value was inspected;
the first user-triggered gpt-transcribe result succeeded. The first actual Korean
translation subsequently verified model access and yielded one timing/usage
sample (current state above); broader speech/translation quality remains unverified.

EN recording -> explicit Stop -> OpenAI gpt-transcribe -> editable English ->
Confirm -> unchanged guarded Insert/Copy. Korean modes are disabled in this
candidate until Phase 3. Audio is bounded in memory to 60 seconds; upload requires
successful microphone release and reader completion. Cancellation, capture limits
and stale results cannot hand off a transcript. The fixed HTTPS request uses
OkHttp 4.12, one-shot multipart, no redirects/replay, bounded response parsing and
call/connect/read/write timeouts. See docs/PHASE2.md for exact behavior.

The private masked key screen uses Keystore AES-GCM and ciphertext in
noBackupFilesDir, verified save/readback, explicit deletion, no key display,
autofill/saved-state opt-outs, and backup/transfer exclusions. Actual OEM transfer
behavior is not tested. Fifty-three unit tests passed, and app/smoke lint had zero
errors (37/3 warnings). Fake save/reopen/delete passed on the phone in 1.123s with
the final smoke helper, and the store was verified empty. Early fixture failures
and exact artifacts are recorded in DEVICE_TESTS.

Missing-key warning test failed at MISSING_KEY_NOTICE_NOT_VISIBLE. Own microphone
proof/capture/commit counts remained zero, draftNONE/cleanupfalse; AppOps showed
no new recording. Source diagnosis: redrawing the bubble before asynchronous
key lookup replaced the clicked host/token. Sol removed only that precheck redraw;
Astra cleared the fix with all continuity/lock/cancellation checks and idle refresh
retained. Rebuild passed all 53 units and lint. Three v3 device runs observed the
warning and passed every no-recording/no-insertion assertion. All three full
methods FAILED later on automated Close cleanup (including the final bounded
own-overlay scroll, OWN_OVERLAY_SCROLL_REFUSED). Stop incidental cleanup retries;
actual menu Close behavior remains unverified. No recording is active and no
draft exists. This is setup readiness evidence, not a full smoke-method pass or
Phase 2 acceptance. Andrew now confirmed key saved and backup done. The non-secret
MindHub checklist records that confirmation. Never rerun fake-key/deletion or
missing-key tests against his live credential. Root verified unlocked/idle,
microphone stopped and SwiftKey selected, then opened the owned single-field
Test message screen. Andrew reported the first deliberate EN sentence was
transcribed correctly and the requested review/Cancel flow passed. Own proof0->1,
REVIEW_CANCELLED, draftNONE, captures/commits0, cleanupfalse; AppOps confirms the
microphone ended after29.097s. That is recording duration, not API latency.
SwiftKey remains selected; no transcript/key/conversation read or screenshot.
No agent-initiated recording/upload, insertion, Copy or Send occurred.

User feedback: tapping EN starts recording, but its status was hard to spot;
he spent time locating the recording indication. He explicitly accepted the test
and deferred more prominent recording feedback/menu improvements to later. Record
that UX requirement for later. The next real speech -> SwiftKey edit -> guarded
Insert test passed: Andrew reported the complete edited text appeared and the
box disappeared. Own REVIEW_COMPLETED, captures0->1/commits0->1, CONFIRMED,
draftNONE/cleanupfalse, latest microphone ended4.368s, SwiftKey selected.
Proof1->3 includes an intervening recording/Stop/review-Cancel trace before the
successful run; its reason was not reported and no insertion happened there.

New measured usability report: Stop is only half visible at the bottom of the
recording panel, although the user could tap it. Fix this narrow reachability
issue before further recording checks. Sol6/xhigh implemented a speech-only
pinned Stop/Cancel row outside scrolling explanatory content; Astra/xhigh cleared
the source. Same host/window dimensions and all microphone, upload, insertion
and key guards remain intact; broader status/menu polish stays deferred.
Controls v4 built/signed, all53 units passed, app lint zero errors/37 warnings.
Installed with replace-in-place, no uninstall/data clearing/key access. Default
debug/release outputs restored OFF, visualfalse/SPEECHfalse. Own service reconnected
idle with proof/captures/commits0, draftNONE/cleanupfalse. Andrew then confirmed
both buttons fully visible without scrolling and direct Cancel behaved exactly
as requested, without review or text changes. Own proof0->1, RESELECT_CANCELLED,
draftNONE/captures0/commits0/cleanupfalse, no Stop event; microphone ended8.803s.
SwiftKey stays selected. This accepts current-phone control visibility and active
Cancel; it does not accept every font/window geometry or cancellation in processing.
The October24 night checkpoint was saved. October25 recovery subsequently passed;
the current requested-stop checkpoint is recorded above.

Previous secure980E build Kakao self-chat microphone -> Stop -> English review -> Cancel
PASSED. Andrew reported the sample review closed and the composer cursor/SwiftKey
returned, with no Confirm/Insert/Copy/Paste/Send. Own proof6 -> 7, captures/commits
unchanged4/4, REVIEW_CANCELLED, draftNONE, cleanupfalse; microphone ended5.265s.
No field/chat content or screenshots were read. Clarified that the microphone
runs and audio is discarded; the displayed sentence is fixed, not transcription.

The first remaining synthetic regression, long middle insertion preserving
Korean/emoji, then FAILED in12.853s at SUCCESS_NOT_CONFIRMED. Its exact-text
assertion passed. The installed diagnostic now measured the missing conjunction:
at29ms, full target/host identity, exact expected context/caret and node agreement
all true while one composing span115..121 remained. Later samples at57-67,
207-217 and557-572ms retained exact125-unit context/caret121 and that same span.
Transaction stayed UNCERTAIN with one commit; test Cancel cleared the draft.
Final proof8/captures5/commits5, cleanupfalse, mic ended624ms. No retry.
Astra Ultra reviewed this new evidence and proposed exact-result confirmation
independent of postcommit composing metadata, with every precommit guard intact.
Andrew explicitly APPROVED that prospective change. Sol6/xhigh implemented product/
unit changes and deterministic smoke fixtures; Astra/xhigh cleared both.
Composed exact result may confirm only with full original-target continuity;
composed nonmatch remains immediately uncertain, and no ended transaction can
be upgraded or retried. The reviewed candidate passed the seven checks above;
the old failure remains a historical failure, not retrospectively confirmed.
The new middle pass did not observe composition; the deterministic exact and
natural Korean checks did. Detailed evidence and limits are in DEVICE_TESTS.

The corrected manual SwiftKey flow now PASSED on secure980E4299...: Andrew
edited the English sample, confirmed, tapped the destination and then the
floating Insert button. He saw the edited sentence and dismissal. Own state
confirmed one new capture/commit (2/2 -> 3/3), CONFIRMED, draftNONE, cleanupfalse;
recording proof count4 -> 5 and microphone use ended after5.318s. This is the
first accepted end-to-end manual edit/Insert flow, not general app/composition
acceptance. Andrew's separately authorized shorter flow also PASSED on the same
build: actual SwiftKey edit/Confirm, then floating Insert without retapping the
restored destination. User reported text insertion and dismissal; own proof5 -> 6,
captures/commits3/3 -> 4/4, CONFIRMED, draftNONE, cleanupfalse, mic ended3.415s.
Independent source/evidence review confirms Insert itself creates a fresh
capture, with no recent-tap prerequisite. Conditional instruction: check the
intended field and cursor, tap the field only if needed, then floating Insert.
This proves the empty synthetic restored-focus case, not that every app returns
focus correctly. No code/build/guard change; post-report verification was read-only.

Andrew asked to continue. A debug-only "KoScribe test editor" launcher was added
to the smoke app, independently reviewed, built/linted, installed, and opened.
It launches only the internal synthetic fixture with the protected field omitted;
it forwards no caller data and automates no product action. Andrew completed
SwiftKey editing and Confirm English, but the large ready panel obscured the
destination. He tapped a separate Paste action, then Insert; insertion was refused
for ACTIVE_COMPOSITION before any product commit. The draft expired. Manual
end-to-end acceptance failed; do not attribute this to user error or count a pass.
Sol implemented and Astra reviewed a compact draggable result toolbar with
clearer refusal feedback; all insertion/composition guards stay intact. Its first
secure-build empty Insert regression failed after one commit: exact text appeared,
but postcommit SPAN_COMPOSING caused terminal uncertainty. This differs from the
manual precommit refusal; cause/timing remains unresolved. No retry occurred.

The synthetic visual session finished and secure REVIEW was restored afterward.
Andrew reported successfully dragging the whole compact control by its Move
handle and selecting the top field. Its hint was mistaken for residual text;
two fixture fields also caused confusion. The screenshot after his reply already
showed draft expiry and the large mode menu, so it does not independently prove
the dragged READY geometry. Own state confirmed two recordings, zero captures/
commits, no draft or cleanup pending, and microphone use ended after 5.111s.
Temporary images were removed. No conversation screenshots or real-app insertion;
the earlier incidental incoming-call frame was deleted.
Sol simplified the manual fixture to one clearly labelled field and made
expired/cancelled reviews collapse to the contextual bubble. Independent source
review passed. The simplified launcher and manual Insert flow are now accepted
for this synthetic case; expiry-collapse visual acceptance remains pending.

Astra Ultra's read-only analysis separated precommit safety from postcommit
observation: Android can mark existing text composing without changing text or
caret. The failed trace rejected composing spans before exact expected-context
and complete target checks. Sol implemented and Astra independently reviewed a
fixture-only diagnostic for that conjunction and bounded later samples, without
changing eligibility, confirmation, or terminal uncertainty. Both fresh runs on
secure980E4299... returned NATURAL_CONFIRMED (5.370s/4.638s): exact text/caret,
one commit each, dismissal, stable result. The failure did not reproduce, so no
composition probe ran and no root-cause fix is claimed. The two-run round is
closed. Copy dismissal/new-keyboard-cycle reappearance also passed in5.853s.
The first simplified-screen manual flow reached READY. Andrew moved the control
but looked for Insert in Android's cursor menu, then pasted the earlier synthetic
Copy sample. Own proof count rose to4; captures/commits stayed2/2, so no KoScribe
Insert or Copy occurred in this flow. The retained COPIED status was from the
earlier automated test. Mic ended after4.639s; the draft subsequently expired.
He clarified that he had not expected the Ko bubble to become a different-looking
result box and requested another try. Root reset only the synthetic fixture and
explained its two rows: EN/Move + Cancel, then Insert + Copy & close. The fresh
attempt passed as recorded above. Whether the earlier Insert row was obscured
remains unmeasured. Any completion-policy change still needs a concrete measured
proposal first.

Earlier stale-node diagnosis: after a commit, the input connection already showed the exact
expected text/caret while the same focused accessibility node retained an old
hint/unknown caret. Refreshing that node made the observations agree. Cache
versus read ordering was not isolated. The fix refreshes the same focused node
after reading the connection and rechecks identity, input generation, focus,
window, and device state before the unchanged exact confirmation. No retry,
guard exemption, or rehabilitation of an uncertain transaction was added.

The earlier fixed scrolling footer resolved clipped controls for the long sample.
The current candidate replaces it with compact Move/Cancel and Insert/Copy rows,
omits the title/result preview, and permits dragging only outside a transaction.
Sol 6 Extra High implemented the changes; Astra Extra High independently reviewed
product and tests. Default/release OFF and recording-only RESELECT remain intact.

## Earlier seven-pass checkpoint (2B00BE44)

All rows below use final product SHA-256 2B00BE44...; exact hashes, methods,
smoke versions, earlier failures, and diagnostic timings are in DEVICE_TESTS.

| Synthetic REVIEW gate | Result |
| --- | --- |
| Edited English -> Copy, original draft preserved, bubble hidden until new IME cycle | PASS 6.708s |
| Edited English -> empty-field insertion, one commit, confirmed dismissal | PASS 4.372s |
| Long English -> middle insertion preserving Korean/emoji prefix and suffix | PASS 4.207s |
| Fixed Korean -> empty-field insertion with confirmation | PASS 4.826s |
| Selected range refused, text preserved, result retained | PASS 4.724s |
| Edited Korean fixed-source rejection -> Cancel, draft cleared | PASS 4.012s |
| Acknowledged but unchanged commit -> terminal uncertainty, no retry | PASS 4.538s |

The unchanged-commit test terminated on WINDOW_OR_FOCUS_CHANGED. It proves
no-retry/uncertainty behavior on that trigger, not the settled-context timeout
branch. Unit tests separately cover unchanged-context rejection. Automated
review edits there used our own EditText accessibility action with SwiftKey visible.
Actual SwiftKey editing and confirmed insertion now passed the separate manual
gate on980E4299... . General composition/prediction acceptance remains unproven.

Candidate/default OFF builds, 37 JVM tests (zero failures/errors/skips), lints
(zero errors; app 23/smoke 3 warnings), and APK signatures passed. Final test-only
Cancel scrolling fix was rebuilt/linted, independently reviewed, and passed.
Its assertions require a cleared draft, unchanged capture/commit counts, and
absence of own review controls even when they are offscreen.
Previous secure diagnostic/default builds passed 37 unit tests and lint, with
25 app warnings and2 smoke warnings, zero errors; signatures verified. Default
and release remained OFF/visual false. The newer approved confirmation candidate
passed40 units (zero failures/errors/skips), lint (zero errors; app25/smoke3
warnings), signatures, and all seven scoped phone gates. Default/release are
restored to OFF/visual false; the installed candidate remains secure REVIEW.

A phone call interrupted one recording before insertion; the unchanged retry
passed after Andrew was finished. Other startup runs lost fixture focus to
SYSTEM windows; their precise cause was not established. Earlier notification
shade interference is documented separately; do not attribute every SYSTEM
interruption to it or Proton Pass.

Andrew reported repeated Proton Pass save prompts. No password was required or
entered. The unused empty password-type fixture is a likely heuristic trigger,
not a confirmed diagnosis. Autofill opt-out alone did not prevent recurrence;
REVIEW tests now omit that field. Protected-field tests retain it by default.
Andrew authorized the prompt's negative action; one exact Android save-button
helper returned NOT_FOUND, so no click occurred. No Proton/global autofill
settings changed. Prompt cessation has not been established.

## Phone and installed artifacts

Galaxy A35 SM-A356E, Android 16/API 36, One UI 8.5; user 0 only. SwiftKey remains
selected; Wispr remains enabled. Default SMS app is Google Messages. Phone is
connected at the latest check. The current speech setup checks finished
with draftNONE and microphone stopped; no test is running. Do not assume a synthetic screen
remains foreground after instrumentation cleanup.
Verify live readiness next session. Fixture cleanup may return
to a real app; never assume the foreground is still synthetic.

Installed MVP product: `app/build/mvp-reuse/TRANSLATION-persistent-ko-v3.apk`,
SHA-256 `EA8D45E03B1B5818BAAE9CC6E887873659AB229470BCE499830D0D744F3D0A39`.
Secure REVIEW, real speech/translation enabled, manual Insert, AUTO_INSERT=false.
Keep live key intact. Saved pre-MVP manual rollback:
`app/build/translation/TRANSLATION-actions-v2.apk`, SHA-256
`EEE3459902AFF0AE7F15B230D661C5E527AF4BA339ECF6507216761BD78FEEA8`.
Saved automatic diagnostic candidate:
`app/build/automatic-insert/AUTO-window-diag-v4.apk`, SHA-256
`79F9B730216D9C99B8EEA4B27E37D7D5C9E32EEDC4BC7A03989FA73CE21E7A3D`.
That candidate is REVIEW/AUTO=true and speech/translation/visual=false; it is
not currently installed and must not be confused with the working speech build.
Saved first-translation baseline: `app/build/translation/TRANSLATION-v1.apk`,
SHA-256 `810D9564F5D169E69E08C5617FE5F14FCE94189AE71280C9252FFC8CEEB4BF18`.
Saved Phase2 baseline: `app/build/speech-input/SPEECH-idle-diagnostics-v5.apk`,
SHA-256 `5579B7FAE962CD93B97B14720C8431565268E04944C4E7B0BDFD9B2F15A62147`.
Previous controls/Cancel baseline remains saved as SPEECH-controls-v4.apk,
SHA-256 `524133623674E42B4BE8E5745C92BAD85A649D1C46AD46EF9181441858461F05`.
Successful ASR/edit/Insert baseline remains saved as SPEECH-secure-v3.apk,
SHA-256 `F2079E8AE1181930911E7820AD4A735A56911F1C122FE06CA76DC594E0F811F9`.
Phase 1 rollback: `app/build/composed-confirmation/REVIEW-secure.apk`,
SHA-256 `3AA18446275E46E3712D5232EC8D02DC4AEF0D3C1D88D7CE7CAECE6080DF99DD`.
Earlier seven-pass product remains saved at app/build/confirmation-refresh/REVIEW.apk
with SHA-256 `2B00BE44077579BBD92D3D6A8D7FCED7E7391E17B05F56B5D1652444F4AD4D9E`.
Installed smoke: `app/build/mvp-reuse/smoke-persistent-ko-v3.apk` (ignored).
SHA-256 `C8D062B538D15CFDFBA7DCA82FE353368735E06A1D321D604B9D6B9FCD77A83B`.
New automatic tests are exact opt-in/API-free; never run the whole suite or any
earlier credential/missing-key methods against the saved live key.
Older smoke/product artifacts remain under their recorded ignored build folders.
Ordinary `app/build/outputs/apk/debug/app-debug.apk` has been rebuilt as OFF with
VISUAL_TEST=false, SPEECH_INPUT=false and TRANSLATION_INPUT=false. Release flags
are also disabled. Do not substitute ordinary output for the saved test artifact.
Prior diagnostic, refresh-only, and earlier smoke APKs are retained in ignored
build folders. Detailed source review hashes are in DEVICE_TESTS.

Last v3 checkpoint: REVIEW_COMPLETED, proof3/captures1/commits1, draftNONE,
CONFIRMED/cleanupfalse; mic ended4.368s. Newly installed controls v4 reset own
counters. Final controls v4 state: RESELECT_CANCELLED, proof1/captures0/commits0,
draftNONE, confirmationNONE, cleanupfalse; microphone ended8.803s, no Stop event.
SwiftKey remains selected. All three real-app scopes are consumed;
fixed unsent drafts are for Andrew to remove manually. Only the static fake
credential marker was saved/deleted during setup. Andrew subsequently saved his
real key privately and confirmed backup; it was not inspected. Real transcription,
review Cancel and edited-text insertion are user-confirmed. No Send/Enter,
conversation inspection, screenshot, or keyboard change occurred. Current-phone
control visibility and active-recording Cancel passed. That was the October24
night checkpoint. Current October25 idle diagnostics/readiness are tracked above.

## Next work and gates

Current work is complete for the selected K installation, bubble reuse/live
restore and bounded Karrot diagnosis. Await Andrew's visual/daily-use feedback.
The next planned product acceptance is Korean meaning/tone in both forms and
latency/cost, under separately prepared owned-editor tests.
Karrot uses Copy & close/manual Paste. Automatic insertion and
the paired-occlusion proposal are deferred; Korean preview remains optional.
No new real-app Insert trial is authorized.

1. Preserve both manual passes. The shorter instruction is conditional on the
   intended field/caret already being restored. Current-build preservation,
   selection/refusal, uncertainty and geometry coverage remains bounded by the
   recorded tests; do not generalize this empty-field pass to those cases.
   The old composition diagnostic round is complete. The approved fix passed its
   scoped checks; do not retry uncertain commits or reopen that probe round.
2. Preserve all three app passes; their scopes are consumed. Phase 2 code is
   reviewed, built and unit/lint checked. Credential fake test passed; missing-key
   safety assertions passed, with full-method Close cleanup failures recorded.
   Key entry and backup are user-confirmed. Synthetic real speech/review/Cancel
   and speech/edit/Insert passed. The clipped Stop fix and manual active-recording
   Cancel also passed on controls v4. Do not repeat those gates without new evidence.
   No API keys in chat or shell; no unattended audio upload, fake-key/deletion
   or missing-key reruns. Offline failure and fresh online recovery passed on v5;
   the bounded Phase2 gate is accepted. Phase3 confirmed-English translation is
   now implemented/reviewed and entering owned-editor testing. Keep the key intact. Broader
   reliability remains a later phase; the original morning readiness cause is open.
3. For broader daily-use reliability, extend selected/caret/navigation and
   composition coverage, small-height/large-font/rotation/split-screen, and
   lock/service recovery. These remain limits; do not silently turn the full
   matrix into new prerequisites for beginning speech after the app round.
4. Assess direct insertion's benefit against the accepted launcher -> mic ->
   editable English -> 요/반말 -> Copy & close -> manual paste fallback. Do not
   spend indefinitely on integration without measured user benefit.
5. Phase3 needs user-reviewed meaning/tone in both Korean forms and measured
   latency/cost. Model remains gpt-6-luna/xhigh; first translation verified account
   access and yielded one timing/usage sample. Key/DeveloperStuff backup are confirmed. Preserve that
   credential. Improve recording-state prominence in the later UI phase.

Earlier RESELECT synthetic gates proved keyboard-based visibility, dragging,
Hide suppression, and saved position after service restart. Earlier Stage 1
proved >3-second unbound recording -> Stop -> readonly review -> Cancel in Kakao
with zero destination captures. Those results apply to their recorded builds;
they are not full current-build real-app acceptance. See DEVICE_TESTS for history.

## Durable choices

- Bubble is the main interface; three visible modes 요 / 반말 / EN.
- Editable English review for every message initially; skip option later.
- Record/review without a destination. Prepare result, then Andrew checks the
  intended field/caret, taps it if needed, and taps Insert; only Insert starts
  a fresh guarded capture.
- Preserve existing text; one commit maximum; ambiguous attempt stays terminal.
  Keep SwiftKey; no replacement keyboard or automatic Send/Enter.
- Close only the result panel after Copy or confirmed insertion; keep the small
  K bubble available while SwiftKey is open. Explicit Hide remains.
- Personal on-phone key entry with Keystore-backed encryption, no key in Git/APK/
  logs. Translation choice gpt-6-luna/xhigh; OpenAI transcription baseline recorded
  in RESEARCH. First translation access and one edited 요 case passed; broader
  quality/latency/cost remain open. Scoped speech checks passed.
- Floating icon is the selected Spoken K with translucent light gray body.
  Broader UI, permissions/battery/reboot UX, signing and distribution remain later.

## Repository and tools

Private repository: https://github.com/drew345/KoScribe . main tracks origin/main.
Reviewed confirmation change: 56a3d39; Kakao pass: 3fb62d4; two-app scope: be6eb94.
Google Messages pass/Instagram handoff is recorded afterward; use git log for its ID.
Inspect staged files and scan for secrets before publishing.

ADB/SDK: C:\AI\Codex\Tools\android-sdk (API 36/build tools 36.0.0).
JDK: C:\AI\Codex\Tools\openjdk21\jdk-21.0.12.1+1.
Gradle wrapper 8.13; cache C:\AI\Codex\Tools\gradle-cache.
Use adb -d, user 0, and the non-suppressing KoScribeTestRunner. Root alone
operates the phone; run exact opt-in methods separately and inspect every result.
