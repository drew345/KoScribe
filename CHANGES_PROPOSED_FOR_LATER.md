# Changes proposed for later

Updated: 2026-12-12 (Asia/Seoul).

Andrew is trying the current MVP and will report anything needing an immediate
fix. This is the standing list of later improvements and unfinished acceptance
work. Recording an idea here does not start its implementation. Current installed
build and measured results remain in [PROGRESS.md](PROGRESS.md).

## Deferred changes

1. **Automatic insertion after English approval.** Deferred again on November 5
   in favor of editable Korean in the manual MVP. The owned A35 test proved
   changed-field refusal and manual recovery. Two unchanged-middle runs reached
   the original field but refused before committing. The later trace identified
   six queued window notifications, including an added system window of unknown
   purpose. Preserve the default-OFF experiments and the records in
   [DEVICE_TESTS](docs/DEVICE_TESTS.md#system-managed-swiftkey-and-first-guarded-return-on-november-5).
   Any future attempt still requires owned empty/middle preservation, changed
   destination and interruption checks, then separate external acceptance.

2. **Make recording and processing states more obvious.** Andrew initially did
   not realize tapping a language choice immediately started recording. Improve
   the prominent recording label, timer or visual indicator; consider optional
   start/stop vibration or sound. The choice of feedback is still open. Stop and
   Cancel visibility was already fixed and phone-tested; broader menu polish
   remains later work. A mode-labelled recording banner and elapsed timer are
   now installed and phone-tested. Andrew found the first 3-bar pulse too small
   and the current 11-bar pulse too large, but chose to keep the latter for now.
   Later try a more restrained indicator or a voice-reactive waveform, after
   deciding whether the extra signal merits touching the audio-read path.
   Optional vibration/sound and clearer processing feedback remain proposals.

3. **Korean preview and editing.** Delivered in the November 5 manual MVP
   after four owned-fixture checks passed. The result panel shows the prepared
   Korean and supports local edits before Insert or Copy & close. Current
   implementation and acceptance status are in [PROGRESS](PROGRESS.md).

4. **An option to skip English review.** Initially every message keeps editable
   English review, as agreed. Later offer an explicit preference for skipping
   review when transcription is trusted. Decide its behavior and safeguards
   separately from automatic insertion after approval.

5. **Background readiness and recovery with minimal notification clutter.**
   Investigate idle survival, Samsung battery/sleep settings, service reconnection
   after updates/reboot/unlock, and an understandable status/repair screen.
   Andrew prefers KoScribe's current lack of persistent alerts. Compare the
   existing accessibility-overlay architecture with alternatives only when
   measured reliability or interaction benefits justify them. Keep the Wispr
   screenshot below as a reference; persistent notifications are not a selected
   KoScribe feature. Wispr's public setup guide attributes its ongoing notice
   to background operation, not to the insertion method (see docs/RESEARCH.md).

6. **Better compatibility with unsupported editors, including Karrot, OpenAI dot and Instagram comments.**
   On December 12 Andrew prioritized Korean in Google Messages, then Gmail
   and ChatGPT. The final signed build passed unedited spoken 요 Insert
   in an empty field in each app without an extra tap after translation.
   The shared floating review and the rule for focused, untyped empty fields
   are tracked in [PROGRESS](PROGRESS.md). Recheck return from explicit English
   or Korean editing separately from the no-edit preview. Existing or reused
   text in custom editors still needs evidence that the original text and
   cursor are preserved. The November 29 spoken EN checks in Instagram
   comments and fresh ChatGPT chats passed on that daily build.

   The November 27 reviewed-Korean experiment passed the normal result panel’s
   saved-edit, post-write warning and pre-write field-switch tests on the A35.
   Andrew then saw his own edited Korean appear once in an unsent Karrot DM.
   An exact read with an end caret preceded a focused-node mismatch by 17 ms.
   Andrew selected a narrower dismissal rule for the empty Karrot box. A fresh
   read of the saved Korean and reported end cursor in the original field can
   close the panel after one write. A field switch before that read completes
   retains the warning in the signed test editor.
   Andrew subsequently verified that the panel closed when the saved Korean
   appeared once in Karrot. He also verified direct Insert without editing
   or retapping the empty DM field. The daily configuration now allows one
   write per fresh draft. Two fresh drafts confirmed in one service run in the
   signed editor, with a field-switch warning between them. Repeated everyday
   Karrot use, a reused composer after clearing it, and prefilled Karrot
   fields remain open compatibility cases.
   [Daily build tests](docs/DEVICE_TESTS.md#november-27-daily-build-on-the-a35).
   [No-retap result](docs/DEVICE_TESTS.md#november-27--karrot-insert-succeeded-without-a-second-field-tap).
   [Real DM result](docs/DEVICE_TESTS.md#november-27--edited-korean-appeared-once-in-an-unsent-karrot-dm).
   [Reviewed Insert tests](docs/DEVICE_TESTS.md#november-27--reviewed-korean-through-the-normal-insert-button).
   On November 19 Andrew selected the empty Karrot composer for the next
   compatibility experiment. The Android 17 port and its five owned
   tests are tracked in [PROGRESS](PROGRESS.md) and [INSTRUMENTATION](docs/INSTRUMENTATION.md#android-17-empty-composer-experiment-november-19).
   One real Karrot DM passed the read-only destination proof on November 20.
   Three further signed-editor checks passed. Selection and a between-read edit
   were preserved. An acknowledged request with no visible change left the
   draft available and stopped after one attempt. [Device record](docs/DEVICE_TESTS.md#november-20--selection-and-between-read-change).
   Andrew observed the first fixed phrase appear once in a real Karrot DM after
   one manual Insert. The signed editor has now verified the diagnostic for a
   known class change. In the second unsent real DM, the phrase appeared once
   and the focused accessibility node failed its identity check at 62 ms.
   The signed editor reproduced the same node-identity refusal for both a
   changed virtual node and a real switch to a lookalike field. The later
   input-session generation changed only in the switch case. On November 27
   the paired timing tests showed that Android still reported the original
   input session at the first mismatch in both cases. In the switch case the
   new start arrived 37 ms after refusal. Confirming through a replaced node
   still needs evidence that distinguishes the actual destination at decision time.
   [Timing measurements](docs/DEVICE_TESTS.md#november-27--input-session-timing-at-the-first-node-mismatch).
   A separate precommit test on November 27 switched between two empty fields
   during the final read. The existing node check refused before writing even
   with the original keyboard session still reported. The unchanged-field
   control confirmed one write.
   [Precommit results](docs/DEVICE_TESTS.md#november-27--switching-empty-fields-before-a-karrot-style-insert).
   Preserve all precommit checks and the one-write limit. [Device record](docs/DEVICE_TESTS.md#november-21--same-editor-and-lookalike-field-after-insert).
   The November 21 Instagram comment result is recorded below. [Device record](docs/DEVICE_TESTS.md#november-20--first-manual-insertion-in-a-real-karrot-dm).
   [Device receipt](docs/DEVICE_TESTS.md#november-20--read-only-check-in-a-real-karrot-dm).

   On November 20 Wispr delivered one phrase through the same text-commit
   operation KoScribe already uses. The signed receiver exposed Karrot-like
   metadata and SwiftKey served the field. KoScribe subsequently passed its
   shared destination checks in an untouched empty field with writes disabled.
   The saved post-clear case blocked earlier. One guarded manual Insert in
   the untouched signed fixture on Android 17 passed, with exactly one commit
   and same-session callback confirmation.
   [Device receipt](docs/DEVICE_TESTS.md#november-20--guarded-manual-insert-in-the-untouched-field).
   [Decision comparison](docs/DEVICE_TESTS.md#november-20--untouched-empty-field-compared-with-the-recorded-clear).
   [Wispr observation](docs/DEVICE_TESTS.md#november-20--wispr-in-the-signed-test-editor).

   The no-write comparison found that a fresh read distinguishes a retained
   character from the cleared fixture, even when the cached caret is zero
   in both. Adding and clearing a character before the read also produced
   empty. A future change that would re-enable Insert still needs independent
   evidence for the intended field and selection after the notification.
   [Comparison and edit-then-undo control](docs/DEVICE_TESTS.md#november-19--cleared-field-compared-with-a-genuine-later-edit).

   The November 20 test delivered one tap to the blocked empty field, but
   the post-tap status report timed out. Before a future trial, verify a
   bounded diagnostic that records callback receipt, same-target validation
   and observation-window completion independently of the full service dump.
   [One-tap result](docs/DEVICE_TESTS.md#november-20--one-tap-in-the-blocked-empty-field).

   Andrew reported OpenAI dot as another failing destination on November4; no
   focused-editor diagnosis has yet established its cause. This remains a
   separate follow-up to the selected automatic-flow goal. The
   current metadata probe found that Karrot does not expose the focused/editable
   field information guarded Insert requires. Keep Copy & close followed by
   normal Paste as the MVP route. Any future integration needs preservation and
   destination evidence; a blinking cursor alone is not sufficient reason to
   remove the safeguards.

   November 27 review proposals: test whether manual Insert still observes the
   same served input session and focused field immediately after its precommit
   editor read. Consider recording the first failed check and whether a write
   was requested for each manual tap, using fixed codes and existing observations.
   OpenAI dot is the first undiagnosed destination. For Instagram comments,
   a longer passive observation could establish whether focus ever returns
   without a tap. On November 27 the paired Karrot timing test found that the
   switched input session was reported 37 ms after the identity check stopped;
   see `2d52d00` on `codex/karrot-android17`.

   On November 29 the ChatGPT Android app showed the same initial
   focus/editable refusal as Karrot. Two stable relative empty reads with
   corroborating initial zero caret passed, and the shared guarded writer
   confirmed one manually inserted fixed EN sample and one separately scoped
   spoken EN result. Repeated use and a shared eligibility rule for editors
   that expose this evidence are still open. [ChatGPT device record](docs/DEVICE_TESTS.md#november-29--spoken-en-insert-in-chatgpt).

   November5 source research verified ThumbFree's same-input-session virtual-field
   tests, a useful future adapter test reference. Its noneditable-host fallback
   and contextual postcheck are weaker than KoScribe's current destination/caret
   contract, so they are not accepted compatibility fixes. Ramblr's whole-field
   replacement and Verbally's unverified-write retries are unsuitable. No verified
   Karrot/dot results were found in this research; current scopes remain unchanged.

   On 2026-10-29 Andrew tried Insert into an empty Karrot chat and then tapped
   the field and tried again. Both were refused; KoScribe's own counters show no
   commit. Same-node metadata remained focused=0, editable=0 and input type zero
   even after a refresh. A later no-read diagnostic reached the pre-read
   boundary with stable input/root/node metadata, but did not establish the
   caret or safe insertion. A later approved single connection read returned
   an empty sample with unknown absolute offset. A safe alternative needs
   relative caret/context and postcommit evidence. Two November 20 experimental
   writes reached the unsent DM as observed by Andrew. KoScribe's postcommit
   verification stopped on a node mismatch. The daily build still refuses
   before writing even after refocus. Andrew paused the investigation on
   November 21. [Resume record](https://github.com/drew345/KoScribe/blob/a634e8d64890feaf9f56e56387cd52979b18dc4b/PROGRESS.md).

   On 2026-10-28 Andrew reported that KoScribe would not paste text into
   Instagram comments, while Instagram DMs work. On October 29 he clarified
   that the floating Insert first refused destination verification, then worked
   after he tapped the comment field again. The cause remains unverified. Preserve
   this successful reselect behavior while investigating reliability.
   On November 21 Andrew tested again: direct-message insertion worked, and
   insertion into a comment under someone else’s post failed. The failure stage
   and the effect of refocusing in this attempt were not measured. In a subsequent
   no-write comparison, the DM remained recognizable after review, while the
   comment field lacked input focus in both return samples. A deliberate tap
   restored its empty-field and cursor checks. In a subsequent daily-build trial,
   Andrew tapped that field to bring SwiftKey back, tapped Insert once, and saw
   the phrase exactly once in the unsent comment. KoScribe confirmed one commit.
   [Device record](docs/DEVICE_TESTS.md#november-21--unsent-instagram-comment-after-refocus).

   Wispr's public Android documentation says its own insertion can fail and
   then falls back to clipboard. Compare Wispr's actual behavior in Karrot with
   an unsent draft before assuming it has a general solution for this editor.
   On 2026-10-29 Andrew reported that Wispr did insert directly into Karrot on
   his A35. This supports investigating a narrow Karrot adapter; it does not
   reveal Wispr's internal implementation or justify dropping KoScribe's guards.

   **November 19 proposal for explicit Insert.** Andrew selected the Karrot
   port and the five owned-editor checks. The reviewed candidate is on
   `codex/karrot-android17` at `b6ce076`. The original proposal was to start a compatibility candidate
   from the November 17 Android 17 correction on `codex/insertion-regression`.
   Bring over the empty-field experiment and its tests from the [November 6
   checkpoint](https://github.com/drew345/KoScribe/blob/dc7f6a02e73b67bc783f56331910bcc3cbb95512/PROGRESS.md).
   Recheck its one successful owned-editor insertion on the combined build.
   The five outstanding checks cover a hidden selected suffix first, a callback
   after clearing the field, selected text, a destination switch, and a commit
   acknowledged without any text change. An ambiguous commit stays terminal.

   In a future Karrot check with writing disabled, compare the ordinary Insert
   checks after review with the signals available through the input connection.
   While Andrew types a fixed sample into an empty composer, observe whether
   the cursor event comes from that exact field with the expected indices and
   character count in the same input session. Record only match flags. Typing
   previously produced input-method callbacks. Whether KoScribe's own commit
   would yield usable confirmation in Karrot remains open. If the evidence
   supports a write trial, limit it to one explicit Insert in an empty unsent
   draft, check the exact result and caret, and leave Send to the user.

   In Instagram, compare DM and comment fields just after returning from review
   and again after a deliberate field tap. A restored input session would give
   a concrete reason to prompt for the tap before offering Insert. The October
   DM pass and the user-reported comment recovery predate the Android 17 fix.
   If a verified editor later fails at the write itself, a separate owned-editor
   experiment could test Android's [native Paste command](https://developer.android.com/reference/android/accessibilityservice/InputMethod.AccessibilityInputConnection#performContextMenuAction(int)).
   That route would replace the clipboard and require an explicit choice of
   Paste as the sole write, with the same destination and result checks.

7. **Broader layout and interruption resilience.** Test large fonts, small usable
   screen heights, rotation/split-screen, keyboard and app switching, calls,
   lock/unlock, draft expiry and service restarts. Improve compact controls and
   recovery where these tests expose problems. Existing tests cover bounded
   scenarios, not all daily-use combinations.

8. **A complete launcher-based fallback.** Keep the accepted direction available:
   home-screen app → microphone → editable English → choose 요/반말 → translate →
   Copy & close → normal Paste. The bubble already offers Copy & close; this
   complete launcher workflow has not been built.

9. **Personal installation and settings polish.** The visible “Phase 1” app and
   accessibility labels were replaced with KoScribe in the version 0.2
   in-place update. On December 12 the setup screen's **Open test message**
   was mistaken for the place to test Insert. Label this field as dictation
   and Copy practice, and explain that manual Insert requires an external
   app. Keep the own-app exclusion. Later move beyond debug-only feature switches to a
   deliberately configured personal build and signed update process; continue
   improving setup/status controls.
   Protect the existing key and signing material; keep secrets outside Git and
   the APK, with confirmed DeveloperStuff backup for irreplaceable credentials.

10. **Custom vocabulary and correction rules for dictation.** Requested by
    Andrew after English transcription missed Korean app/brand and coffee-shop
    names during MVP use. First examples, preserved exactly as he supplied them:
    **Dangun pay** and **Twosome cafe**. Later evaluate a personal vocabulary list,
    pronunciation aliases and explicit corrections, with corrected English still
    available for review before translation. Preferred English/Korean spellings
    and the actual misrecognized forms have not been specified; confirm those
    when implementing rather than inventing replacement mappings. Deferred;
    no transcription or replacement behavior has changed.

11. **Visual design and accessible controls.** The October 31
    [phone screenshot audit](docs/design/UX_AUDIT_2026-10-31.md) found oversized
    mode/review surfaces, equal-weight gray buttons, a collision with Wispr's
    bubble, and a result control that does not show the Korean before Insert.
    Keep all three visible mode choices, editable English review, manual Insert,
    Copy & close, explicit Cancel/Hide, and SwiftKey. A compact native visual
    system is now implemented; any Korean snippet remains the unsettled option
    in item 3. Move can be tapped to switch sides as well as dragged. Assess
    TalkBack, larger type, reduced motion, contrast, and narrow viewports on
    device. The new recording panel uses a restrained decorative pulse with
    visible Stop and Cancel in the A35 sample check. Improve processing
    feedback or consider truly voice-reactive motion under item 2.
    Compare three visual directions in the
    [owner-private design review](https://koscribe-design-review.user78395.chatgpt.site)
    as the original HTML concepts. Andrew's review favored the compact mode card and proposed
    recording panel. The revised comparison uses the app's actual Spoken K
    foreground for the current bubble and a more square rounded-corner proposal
    inspired by Wispr's shape, without copying its mark. Bubble position remains
    user-draggable, so no position feature is proposed. Mode choices omit English
    politeness sublabels; the recording state may show Polite/Informal. Distinct
    secondary Hide bubble and Close panel buttons explain their current behavior.
    English review keeps a small label and editable text, without the proposed
    extra question/step heading. The result panel has one Cancel and a pill Move
    handle, no Korean preview, and remains necessary for manual Insert for now;
    eliminating it later is an idea, not implemented. The launcher/app home is
    separate from the daily bubble flow.

## Remaining acceptance work

- **Korean meaning and tone in both forms:** requests, apologies, questions,
  negation, names, numbers, scheduling and longer messages. One real edited 요
  translation passed; broader quality and 반말 acceptance remain open.
- **Latency and cost:** measure transcription and translation separately before
  proposing a different model or reasoning setting. The agreed translation
  model stays in place until a change is discussed.
- **Insertion preservation and recovery:** broaden current-build coverage for
  existing Korean/English/emoji, middle insertion, selected text and composition,
  alongside repeated use. Preserve the one-attempt rule for ambiguous commits,
  Microsoft SwiftKey and manual Send. Existing real-app trial scopes are consumed.

The selected light gray, translucent Spoken K and persistent small bubble after
completion are implemented and phone-tested. They are not pending design items.

## Wispr notification reference

Andrew supplied this image on 2026-10-26 and reports that these notices remain or
return after Clear. The original JPEG is preserved here:

![Wispr Flow overlay and dictation-ready notifications](docs/references/wispr-flow-notifications-2026-10-26.jpg)

- **Upper card:** the visible title is truncated to “Wispr Flow is displ…”. It
  appears to be Android's notice that an app is displaying over other apps.
  The full title is not visible. Wispr's own troubleshooting documentation
  discusses Android's overlay notification. This is a system visibility notice,
  rather than evidence of an insertion failure. [Wispr troubleshooting](https://docs.wisprflow.ai/articles/5002934560-Troubleshooting-the-Flow-Bar-%28Desktop%29-and-Flow-Bubble-%28Android%29)
- **Lower card:** Wispr Flow says “Voice dictation is ready”. Its setup guide
  explicitly associates this ongoing notification with background operation.
  The screenshot alone does not establish active microphone recording or the
  exact mechanism that restores a cleared notice. [Wispr Android setup](https://docs.wisprflow.ai/articles/8858845757-setup-wispr-flow-on-android-android-settings)

**Technical interpretation, checked 2026-10-26:** Android foreground services
have an associated status notification. KoScribe currently uses an accessibility
service and accessibility overlay; its manifest has no app-owned foreground
service or notification permission. These are different architecture choices.
The notification difference is a useful research lead for background readiness.
It does not establish why Wispr can insert automatically or show that adding a
notification would solve KoScribe's destination-continuity issue after review.
[Android foreground services](https://developer.android.com/develop/background-work/services/fgs),
[current manifest](app/src/main/AndroidManifest.xml),
[review-return evidence](docs/DEVICE_TESTS.md).

Preserve Andrew's preference for quiet operation when evaluating a future design.
Any required system notification belongs to the chosen architecture and its
Android requirements; adding an alert alone grants no additional editor access.
