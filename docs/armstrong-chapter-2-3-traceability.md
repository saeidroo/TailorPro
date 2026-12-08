# Armstrong Chapter 2–3 traceability study

Research date: 2026-11-23. Reference: Helen Joseph-Armstrong, Patternmaking for Fashion Design, 5th edition, Pearson, Chapters 2–3.

## Source verification and limitations

Pearson confirms Chapter 2, Form Measurements and Figure Analysis; Chapter 3, Drafting the Basic Pattern Set; Chapter 14, Sleeves. The publisher describes revised drafting procedures for front/back bodice and sleeve and fitting corrections:
- https://www.pearson.com/en-us/pearsonplus/p/9780137549436
- https://www.pearson.com/en-us/subject-catalog/p/Armstrong-Patternmaking-for-Fashion-Design-with-DVD-5th-Edition/P200000001316?view=educator

Detailed Chapter 2–3 instructions reviewed here came from searchable third-party hosted copies, not a licensed Pearson eText. Original diagrams and full surrounding text must be checked against a legitimate complete copy before production implementation. This note paraphrases the method and does not reproduce diagrams or extended text.

Accessible locations:
- Chapter 2 measurement definitions, printed pp. 36–39: https://studylib.net/doc/28335900/patternmaking-for-fashion-design---pdfdrive--
- Chapter 3 front/back drafts, printed pp. 45–49: https://studylib.net/doc/28335900/patternmaking-for-fashion-design---pdfdrive--

## Chapter 2 measurement protocol

The source defines horizontal arcs from center lines to the side seam and specifies measuring the same half of the front and back. These are not generic full circumferences divided by four.

### Front horizontal measures
- Across shoulder: shoulder tip to center-front neck.
- Across chest: center front to 1 inch above the mid-armhole pinhead.
- Bust arc: center front, over bust point, ending 2 inches below armplate at side seam.
- Bust span: across bust points, divided in half.
- Waist arc: center-front waist to side-waist seam.
- Dart placement: center-front waist to side-front/princess landmark.

### Back horizontal measures
- Back neck: center-back neck to shoulder at neck.
- Across shoulder: shoulder tip to center-back neck.
- Across back: center back to 1 inch above mid-armhole pinhead.
- Back arc: center back to bottom of armplate.
- Waist arc: center-back waist to side-waist seam.
- Dart placement: center-back waist to side-back/princess landmark.

### Vertical measures
- Center length front/back: neck to waist (front path passes over bridge).
- Full length front/back: waist to shoulder at neck, parallel to center line.
- Shoulder slope front/back: center line at waist to shoulder tip.
- Bust depth: shoulder tip to bust point.
- Shoulder length: shoulder tip to neck.
- Side length: mark below armplate at side seam to side waist.
- New strap: shoulder/neck corner to bottom of waist band at side seam.

The source also describes preparing the model and marking center lines, neckline, mid-armhole and armhole-depth landmarks. The UI must define these landmarks and measuring directions, not just display a label.

## Chapter 3 front bodice construction trace

Paraphrased sequence from the accessible text, pp. 45–47:
1. Establish full length and front across-shoulder construction lines.
2. Set center-front length and bust-arc width with the source's stated ease.
3. Locate shoulder slope, bust depth and shoulder length.
4. Locate bust point from bust span.
5. Establish chest guideline and front dart placement.
6. Locate strap/side region and side length.
7. Complete waist from the front waist arc, with separate ease and dart take-up.
8. Construct and true the waist dart relative to bust point.
9. Shape armhole through the named shoulder/chest guide landmarks and draw neckline from shoulder/center-front framework.

Source-specific values visible in the instructions include full length + 1/8 inch; front across shoulder less 1/8 inch; bust arc + 1/4 inch; shoulder slope + 1/8 inch; across chest + 1/4 inch; bust span + 1/4 inch; waist arc + 1/4 inch ease; and standard front dart point offset 5/8 inch from bust point. These belong to this standard draft and its stated form/cup assumptions; do not blindly apply them to all figures.

The source describes its standard draft as based on a missy dress form with about a 10-inch bust-to-waist difference and a B cup. It directs personal-fit adjustment when the figure differs. This is not a universal formula.

## Chapter 3 back bodice construction trace

Paraphrased sequence from the accessible text, pp. 48–49:
1. Establish full length, back across shoulder, center-back length and back-arc width.
2. Locate back neck, shoulder slope and shoulder length.
3. Set back dart placement and calculate the back waist arc with its own dart intake and waist ease.
4. Locate side waist from measured side length.
5. Construct shoulder dart from measured shoulder geometry.
6. Establish across-back width and use its construction line to shape back armhole.
7. Draw neckline and armhole through the specified construction landmarks.

Source-specific values visible include back arc + 3/4 inch; back neck + 1/8 inch; shoulder slope + 1/8 inch; shoulder length + 1/2 inch; back waist arc + 1 1/2 inches standard dart intake + 1/4 inch ease (the source notes a different intake for junior/petite); and across back + 1/4 inch. The back is not a mirrored front: it has its own arc, neck, across-back, waist arc, dart placement and shoulder-dart geometry.

## Implementation follow-up — across-chest and across-back ease

The native prototype previously used one-half of the bilateral FRONT_CROSS and
BACK_CROSS values directly as curve-control x inputs. Chapter 3 specifies
across-chest (#15) and across-back (#16) construction widths with an additional
1/4 inch (0.635 cm). The code now adds that allowance before using the values
as preliminary curve-control inputs. It also no longer compares these widths
against a generic quarter of the full bust circumference; the actual measured
front and back arc widths are the relevant local bounds.

This is a limited correction, not a complete armscye implementation. The
current cubic curves still do not guarantee passage through the source's
complete front G–M–square-line or back H–T–square-line landmarks. The fixed
curve-control interpolation and bust-derived vertical depth remain
unverified. The front and back dart shaping also remains preliminary.

## Fitting is part of the method

Chapter 3 has separate bodice, neckline and armhole fitting sections. The maker sews a test fabric, places it on the form/model, measures corrected areas and revises the paper pattern. It discusses bust looseness/tightness, shoulder/armhole gaps, stress folds and alignment.

A closed vector boundary is not proof of fit. A passing curve-length equation is not proof of armhole placement. A sleeve-to-armscye length match cannot repair a wrongly drafted bodice. Fit corrections must be controlled revisions, not silent changes to body measurements.

## Current TailorPro discrepancy

PatternDraftingEngine.bodyPiece currently:
- derives quarter bust, waist and hip from circumference/4;
- adds one shared bust-ease value to all three levels;
- uses fixed shoulder drop;
- derives armhole depth from bust circumference;
- uses front/back cross widths as cubic armhole control-point inputs;
- positions waist dart using a fixed proportion;
- derives dart intake from a clamped bust-minus-waist heuristic;
- defaults missing front length to back length + 2 cm;
- uses one generic body-piece construction function for front and back.

These are prototype heuristics, not demonstrated Armstrong Chapter 3 construction.

## Measurement catalog audit — current repository state

The source-traceability requirements above must be compared with the actual
catalog before adding fields. In the current branch, these values are already
present in `MeasurementCatalog.kt` and are consumed by the native drafting
engine:

- front/back center length and full length;
- front/back across shoulder and shoulder slope;
- shoulder length and back-neck width;
- front bust arc, bust depth, half bust span and across chest;
- back arc and across back;
- front/back waist arcs and dart placements;
- front new strap and side length.

The catalog also correctly keeps several similarly named legacy values
separate: total shoulder width is not either across-shoulder measure; neck
circumference is not back-neck width; bust height is not bust depth; bust-point
distance is not half bust span; and full waist/bust circumferences are not the
front/back arcs. Do not add duplicate keys for measurements that already exist.

The repository has since added explicit side-specific keys to
`GarmentMeasurementKey` and `MeasurementCatalog.fields` for front/back
shoulder slope, front strap, side length, front/back across-shoulder, and
shoulder length (wearer's LEFT/RIGHT). These definitions are also included in
`MeasurementCatalog.entryFields`, so they are available to the shared body
measurement catalog. The existing scalar keys remain for compatibility.

This closes the earlier *missing-key/catalog-definition* gap for those
observations, but it does not close the asymmetric drafting gap:

- `GarmentCatalog.nativeBlouseMeasurements` still requires the legacy scalar
  `FRONT_SHOULDER_SLOPE`, `BACK_SHOULDER_SLOPE`, `FRONT_STRAP`, and
  `SIDE_LENGTH`; it does not yet require the side-specific counterparts.
- `PatternDraftingEngine` still reads those scalar keys when constructing
  the three preliminary blocks. The new side-specific values are not consumed
  to generate separate right/left geometry.
- The current half-pattern/fold and cut-quantity model cannot preserve four
  independent bodice halves and their distinct armholes/seams.
- The catalog's bilateral `FRONT_CROSS`/`BACK_CROSS` entry convention still
  assumes a centered symmetric width before the engine halves it. It is not
  a side-specific across-chest/across-back measurement model.
- `BACK_DART_PLACEMENT` remains waist-dart placement (#20), not a verified
  shoulder-dart placement/shape input.

The customer measurement notebook is wired to these definitions:
`MeasurementsPage` renders `MeasurementCatalog.entryFields`, parses each
non-empty field, and passes the enum-keyed map to the database callbacks.
`TailorDatabase.addDetailedMeasurement` stores those keys as numeric values
in the `measurement_values` JSON column, alongside a record ID, customer ID,
measurement timestamp, and free-text notes. `TailorMeasurement.detailedValues`
restores the independent enum keys. Existing tests verify that paired
LEFT/RIGHT values remain different in the JSON-backed history record.
`bodyValuesChangedForSave` limits order-form history writes to explicitly
edited BODY fields. The notebook allows partial records; it does not require
both sides to be present.

Editing a history record replaces its JSON value map while retaining the
original measurement timestamp. Method/conditions are represented only by
free-text notes: there are no structured per-measurement method, landmark,
operator, posture, or schema-version fields in this record contract.
`CustomerPatternDraftAdapter.mergeHistory` combines sessions by key, taking
the newest available value for each key; it does not create a single
synchronously measured bilateral set.

This is distinct from the garment drafting form: `fieldsFor(selectedGarment)`
and `nativeBlouseMeasurements` still use legacy scalar requirements, and
`CustomerPatternDraftAdapter.requiredKeys` still requires those scalar keys.
The native drafting engine reads those scalar keys rather than the new
LEFT/RIGHT counterparts. Thus asymmetric values are captured and retained,
but are not yet a required, validated input set for drafting and do not
generate separate left/right geometry. Persistence availability is not proof
of source-faithful geometry.

Do not silently map:
- FRONT_CROSS / BACK_CROSS to bust arc / back arc;
- SHOULDER to front/back across shoulder or shoulder length;
- NECK circumference to back-neck width;
- BUST_HEIGHT to shoulder-tip-to-bust-point;
- BUST_POINT_DISTANCE to half bust span;
- WAIST circumference to either waist arc;
- ARMHOLE circumference to armhole depth.

All app values remain centimetres. Convert any source inches using 1 inch =
2.54 cm with an explicit rounding policy.

## Implementation decision

Do not add duplicate measurement keys or patch current Bezier control points
to imitate the chapter. First verify the existing catalog-to-form-to-storage-
to-drafting data path, then define versioned right/left fields only for the
confirmed asymmetry gaps. Inspect the complete legitimate chapter and figures,
keep Persian landmark instructions traceable to source points, and only then
implement separate front/back construction functions with point-by-point
traceability. Rebuild the sleeve only after the bodice armscyes are verified.
Keep all current blocks preliminary until toile fitting passes.

## Verified application data path — 2026-11-24

The current implementation was traced through the following source files:

- `MainActivity.kt`: the fabric calculator loads the selected customer's
  measurement history, reverses the database's newest-first result, and merges
  each record's detailed values in chronological order. Consequently, the
  newest non-empty value for each key wins; older values remain available for
  keys not remeasured in a newer record.
- `TailorDatabase.kt`: `addDetailedMeasurement` stores the submitted map as
  JSON in `measurements.measurement_values`. Legacy scalar columns are also
  populated for the eight shared legacy measurements. `detailedValues()`
  reads the JSON first and falls back to legacy columns when a key is absent.
- `MainActivity.kt`: prefilled body values are not considered new
  measurements. Only keys marked as edited and classified as BODY are passed
  to `addDetailedMeasurement`. Garment-dimension fields are intentionally not
  written into the customer's body-measurement history.
- `CustomerPatternDraftAdapter.kt`: pattern drafting receives the current
  in-memory measurement map and a separately supplied garment length. The
  saved-history adapter overload reads one selected history record; it does
  not itself merge multiple records.

Important limitation: the calculator's merge is per-key and uses the latest
record containing that key, not a single atomic measurement session. This
preserves partially updated customer records, but it does not record which
measurements were taken together or whether their body posture/measurement
method was consistent. A future versioned measurement-session model should
preserve session identity and side-specific values without changing old JSON
keys or legacy columns.

The history query now sorts by `measured_at DESC, id DESC`, making equal-
timestamp ordering deterministic. This was verified in the current source.
No database instrumentation test was available in the repository paths
inspected during this audit, so runtime persistence and migration behavior
remain unverified by an executed test.

## Confirmed asymmetry gaps — do not infer missing values

The current enum retains legacy scalar keys for
`FRONT_SHOULDER_SLOPE`, `BACK_SHOULDER_SLOPE`, `FRONT_STRAP`, and
`SIDE_LENGTH`, and now also defines side-specific LEFT/RIGHT keys for these
observations. The catalog has corresponding field definitions and explicitly
labels each side as the wearer's side. Do not copy a legacy scalar into both
new side keys: that would manufacture symmetry. The remaining gap is that the
native three-model drafting contract and geometry still consume the legacy
scalars rather than independently constructing right/left pieces.

`BACK_DART_PLACEMENT` is already a distinct key. Its presence does not prove
that it represents a shoulder dart: it is currently labelled as the back dart
placement (#20). A shoulder-dart measurement must not be mapped to it without
a verified source landmark and drafting rule.

## Source-verified side-specific bodice measurements — 2026-11-24

A second source check against the Pearson-hosted Fifth Edition sample and the
Chapter 2 measurement instructions confirms that the current single-value
fields are insufficient for the book's personal measurement chart:

| Chart item | Required observations | Measurement landmark / interpretation |
| --- | --- | --- |
| #7 shoulder slope | Front right, front left, back right, back left | Center line at waist to the marked shoulder tip; compare right and left. A difference greater than 1/8 inch (0.3175 cm) is treated as asymmetry in the source. |
| #8 strap | Front right and front left | Shoulder/neck corner to the bottom of the waistband at the side seam. |
| #11 side length | Front right and front left | Pin mark below the armplate at the side seam to side waist. |

The source's personal measurement chart also records the high side (right or
left) for asymmetric shoulders and hips. The Pearson sample's extracted text
duplicates the back-side abbreviation on the shoulder-slope row; the four
front/back × right/left observations are corroborated by the Chapter 2
measurement explanation and the figure-analysis text. Do not encode the OCR
duplication as two left-side values.

Implementation implications:

1. Preserve the existing scalar keys as legacy inputs. Never copy a legacy
   scalar automatically into both side-specific values.
2. The LEFT/RIGHT keys already use the wearer's side convention. Keep #7, #8
   and #11 distinct; their landmarks and paths are not interchangeable.
3. The current native block engine still accepts one front slope, one back
   slope, one strap and one side length. Until it is revised, report the
   side-specific values as captured but not applied to the generated geometry.
4. A later asymmetric engine must generate independently traceable front and
   back halves for both wearer sides and reconcile side seams, shoulder seams,
   armholes, sleeve joins, darts, notches, grainlines and cut quantities.
5. The source's 1/8-inch threshold is a figure-analysis flag, not a rule to
   average the two sides. Never average or flatten measured asymmetry.

Sources:
- Pearson-hosted *Patternmaking for Fashion Design*, Fifth Edition sample,
  Personal Measurement Chart, printed page 271:
  https://www.pearson.de/media/muster/ext/9781292037486.pdf
- Chapter 2, *Form Measurements and Figure Analysis*, measurement landmarks
  and asymmetric verification:
  https://dokumen.pub/patternmaking-for-fashion-design-fifth-editionpearson-new-international-edition-129202481x-9781292024813-9781292037486-1292037482.html
- Pearson book page and table of contents:
  https://www.pearson.com/en-us/pearsonplus/p/9780137549436

### Pattern-piece consequence of asymmetry

The current engine creates one front half-pattern with `cutOnFold = true`
(except the shirt placket case) and one back half-pattern with
`cutQuantity = 2`. Both are built from one set of front/back shoulder
landmarks. Therefore, simply storing right/left values and continuing to cut
the front on the fold would discard the very asymmetry being captured.

A genuine asymmetric implementation needs four independently traceable bodice
halves (front-wearer's-right, front-wearer's-left, back-wearer's-right,
back-wearer's-left), with explicit orientation and cut instructions. It must
also revisit side seams, shoulder seams, armhole-to-sleeve joins, notches,
grainlines, dart placement, and mirrored coordinates. The existing sleeve
piece and seam-join model currently has one front armhole and one back armhole;
it cannot prove fit for four different armholes. Do not enable side-specific
drafting until those relationships and cut quantities are represented and
tested. Capturing right/left body values can be delivered first, but the UI
must clearly state that the preliminary block still uses its legacy symmetric
inputs until the asymmetric engine is complete.

## Sparse measurement history and future session identity

The live save path has now been checked end-to-end:

- Each call to `addDetailedMeasurement` inserts a new row; it does not replace
  the previous measurement row.
- The form sends only edited, valid BODY keys to that new row.
- When the form is reopened, rows are read newest-first and merged per key.
  A newer value replaces an older value for the same key; keys absent from a
  newer sparse row remain available from older rows.
- Invalid values in a newer row (non-finite, zero, negative or above 500 cm)
  are ignored, so they cannot mask an older valid value for that key.
- This merge is now a pure, unit-testable adapter operation rather than logic
  embedded in the Compose screen.

This is intentionally a **latest-value-per-key profile**, not a guarantee that
all values belong to one coherent measurement appointment. For example, bust
may come from today's appointment while waist remains from an older one.

### Migration contract for the next session-metadata version (design only)

The current database is version 6. The following is the proposed version-7
migration contract; it is intentionally documentation-only until a database
migration test can create version-6 fixtures, upgrade them, and verify both
row contents and indexes.

1. Add nullable `session_uuid TEXT` to `measurements`, then backfill every
   existing row deterministically as `legacy-measurement-<id>`. This preserves
   stable identity across retries and avoids generating a different identity
   each time a migration is attempted.
2. Add `measurement_schema_version INTEGER NOT NULL DEFAULT 1`. Existing
   rows remain version 1. New rows use a single
   `CURRENT_MEASUREMENT_SCHEMA_VERSION` constant, initially 1; increment it
   only when the measurement-key/landmark contract actually changes.
3. Add nullable `measurement_method TEXT`. Keep it null for existing rows
   and for new rows until the UI explicitly captures a controlled method.
   Do not infer `manual_tape` merely because a person typed a value.
4. After backfill, create a unique index on `session_uuid`. Verify there are
   no null or duplicate values before creating the index.
5. Update both legacy `addMeasurement` and detailed `addDetailedMeasurement`
   insertion paths to create a UUID and write the current schema version.
   Keep all existing scalar and JSON columns and their fallback behavior.
6. Perform the ALTER, backfill, validation queries, and index creation inside
   the SQLiteOpenHelper upgrade transaction. If any validation fails, abort
   the upgrade; never delete or rewrite the source measurement rows.
7. Add migration tests for an empty table, multiple legacy rows, stable
   backfill, preservation of sparse JSON/scalar values, and rollback when a
   duplicate or missing session identity is detected.

Do not attach a session UUID to the current merged per-key profile: that
profile can contain values from multiple historical rows. A future drafting
flow must either select one actual session or ask for explicit consent before
building a mixed-session profile, and it must show the age/source of each
merged value.


The current `measurements.id` and `measured_at` already provide a local row
identity and timestamp, so existing rows can be treated as legacy sessions.
They do not, however, record the measurement protocol/schema version or a
structured measurement method. Before relying on sessions for asymmetric
drafting, add explicit metadata in a separate migration:

- `session_uuid`: stable external/session identity; backfill deterministically
  from the existing row identity, and generate a UUID for new sessions.
- `measurement_schema_version`: integer; backfill legacy rows as version 1.
- `measurement_method`: nullable controlled value (for example,
  `manual_tape`, `imported`, `corrected`); unknown legacy values stay null.
- `recorded_by`: optional only if multi-operator support is introduced; do not
  infer an operator from the device owner.

Keep the current JSON and scalar columns readable during migration. Do not
rewrite old measurements into invented sessions or claim that sparse values
were collected together. Pattern drafting should eventually accept an explicit
session/profile selection, validate that all required keys are present in the
selected session (or require a deliberate merge action), and report mixed-age
profiles before producing a draft. Until then, the existing per-key merge is
compatibility behavior only.

## Secure measurement-session migration gate — 2026-11-24

This section is a security and data-preservation gate for the proposed next
measurement metadata migration. It is a design record, not an implementation
or a claim that database migration tests have passed.

### Current security controls verified in source

- `DatabaseKeyManager` creates a random 256-bit SQLCipher passphrase and
  wraps it with AES-GCM. The wrapping key is held under Android Keystore and
  is not exported as raw key material by the app.
- The wrapped payload is stored in app-private preferences. If the wrapped
  value exists but its Keystore key is missing, or the encrypted database
  exists without its wrapped key, opening fails closed rather than silently
  generating a replacement key or overwriting the database.
- SQLCipher is initialized before the database helper is used.
- The manifest explicitly sets `android:allowBackup="false"`.
- The current database open path runs `PRAGMA integrity_check` and checks
  that the customers table exists.
- The plaintext legacy database is retained until the encrypted database
  opens and table row counts have been compared.

These controls are useful but do not prove complete protection of all
customer information. Android documents that disabling Auto Backup may not
disable every device-to-device transfer on all Android 12+ manufacturers.
The app must not treat `allowBackup=false` alone as a complete backup
exclusion policy.

### Migration risks that must be closed before raising DATABASE_VERSION

1. The current plaintext-to-SQLCipher conversion checks table row counts,
   not a content-level comparison. Equal counts do not prove that every
   measurement JSON value, scalar, foreign key, or metadata field survived.
2. The current cleanup path deletes the plaintext legacy database after
   those row-count checks. Do not strengthen or move this deletion earlier.
   Before relying on cleanup, validate the required tables, per-row IDs,
   measurement JSON/scalars, foreign-key consistency, and the expected
   schema version in the encrypted copy. Preserve the source file on every
   mismatch or exception.
3. File deletion is not a guaranteed secure erase on flash storage. The
   migration must minimize the lifetime of plaintext data, keep it inside
   app-private storage, never copy it to logs/cache/external storage, and
   explain the migration outcome to the user without exposing measurement
   contents.
4. The session UUID is an identifier, not an authentication secret. Do not
   use it as a database key, access token, or authorization mechanism.
   Do not put names, phone numbers, body measurements, or other personal
   information inside the UUID or schema metadata.
5. The Android Keystore key and encrypted database are coupled. Key loss
   must remain a hard, recoverable support/error state; never respond by
   deleting the database or generating a new passphrase over existing data.
6. No explicit encrypted export/restore workflow is currently verified.
   Do not imply that disabling backup gives users a recoverable backup.
   Any future export must use authenticated encryption, a user-controlled
   recovery secret or an independently protected key, and an explicit
   restore-validation path.

### Required transactional migration checks

- Run schema alteration, deterministic legacy UUID backfill, schema-version
  assignment, null/duplicate checks, and unique-index creation inside the
  database upgrade transaction.
- Use bound parameters for values; never interpolate customer values into
  SQL. Keep all table and column identifiers fixed in source code.
- Before creating the unique index, query for null and duplicate UUIDs and
  abort on either condition. Do not repair collisions by silently changing
  existing identities.
- Verify every old row retains its primary key, customer ID, timestamp,
  scalar columns, notes, and exact original sparse JSON text. A migration
  must not parse-and-reserialize old JSON merely to add metadata.
- Verify `PRAGMA foreign_key_check` returns no rows and
  `PRAGMA integrity_check` returns `ok` after migration.
- Test a failed migration and prove the transaction rolls back: old schema,
  original row values, and the source plaintext file must remain available.
- Test the plaintext-export path separately from opening/upgrading an
  already encrypted SQLCipher database. They are distinct execution paths.
- Verify both legacy `addMeasurement` and detailed
  `addDetailedMeasurement` insert a fresh UUID and the current schema
  version. Read paths must return metadata without changing old measurement
  semantics.

### Test-environment decision

The inspected app module currently has JUnit and JSON unit-test dependencies,
but no verified Robolectric, Android instrumentation runner, or SQLCipher
database fixture test. Pure Kotlin unit tests cannot prove SQLiteOpenHelper,
SQLCipher transaction, Android Keystore, plaintext export, or rollback
behavior. Do not add production migration code or bump the database version
until an executable Android/SQLCipher integration-test environment is
available and both database-opening paths pass. A test plan or mocked SQL
executor is not a substitute for those integration tests.

### Security acceptance checklist

- [ ] Confirm backup and device-transfer behavior on supported Android API
      levels and document the real recovery policy.
- [ ] Confirm no customer data, passphrase, wrapped payload, or SQLCipher
      key is written to logs, crash reports, analytics, or external storage.
- [ ] Confirm database and journal/temp files remain app-private and are
      handled consistently by SQLCipher.
- [ ] Confirm missing/corrupt Keystore key never triggers destructive reset.
- [ ] Verify encrypted DB content, foreign keys, and all measurement values
      before deleting any plaintext source copy.
- [ ] Run real migration/rollback tests for encrypted and plaintext inputs.
- [ ] Provide a deliberate encrypted backup/restore design before promising
      cross-device recovery.

Security references reviewed:
- Android Keystore system:
  https://developer.android.com/privacy-and-security/keystore
- Android Auto Backup behavior and limitations:
  https://developer.android.com/identity/data/autobackup
- SQLCipher design and database encryption:
  https://www.zetetic.net/sqlcipher/design/
- SQLCipher Android integration:
  https://www.zetetic.net/sqlcipher/sqlcipher-for-android-community/


## Verified front waist-arc geometry gap — 2026-11-24

A source-to-code trace of the current front waist construction found a
confirmed gap. This is recorded as an audit finding; the geometry is not
patched by guessing a replacement coordinate.

Armstrong Chapter 3, printed page 46, Figure 4 specifies the front waist
allocation as:

- From B to F: dart placement (#20).
- From P to Q: waist arc (#19), plus 1/4 inch ease, less B-to-F.
- The remaining dart leg is measured from K through Q to match K-to-F.
- The waistline is then curved from B to F and from R to P.

In the current engine:

- `frontWaistWidth` is calculated from `FRONT_WAIST_ARC + 0.635` cm.
- That value is used in a validation and passed as `waistX` to
  `bodyPiece`.
- In the front branch of `bodyPiece`, `waistX` is not used to locate the
  side-waist endpoint. The endpoint `pointP` is instead derived from the
  strap landmark (#8), side length (#11), and the fixed 1 1/4-inch offset.
- The front waist dart legs use #20 and the heuristic dart intake, but the
  measured #19 does not determine the remaining B-to-Q/P waist allocation
  described in Figure 4.

Consequently, changing a valid front waist arc while holding the other inputs
constant does not currently drive the front side-waist allocation as the
source construction requires. The current range/containment check is not a
substitute for using the measurement in the geometry.

Required correction before calling the front block source-faithful:

1. Reconstruct the front waist construction points and the B–F / P–Q
   allocation directly from Figure 4, retaining the existing #8/#11 side
   construction and explicitly reconciling their shared endpoint.
2. Derive both dart legs from the measured waist allocation and source
   construction, rather than only checking that #20 plus an estimated intake
   fits inside a calculated width.
3. Add geometry tests proving that changing #19 changes the intended
   front waist endpoint/curve and preserves the prescribed dart-leg relation.
4. Verify seam continuity, dart folding/trueing, and front-to-back side-seam
   length compatibility before changing the generated block.

Do not make a quick assignment such as setting `pointP.x = frontWaistWidth`:
that would discard the independently constructed #8/#11 location and could
create a discontinuity or invalidate the side seam. Keep all three model IDs
preliminary until the complete construction and toile fit are validated.

Source trace:
- Helen Joseph-Armstrong, *Patternmaking for Fashion Design*, Fifth Edition,
  Chapter 3, printed page 46, Figures 3–5. Figure 4 waist instructions:
  https://dokumen.pub/patternmaking-for-fashion-design-fifth-editionpearson-new-international-edition-129202481x-9781292024813-9781292037486-1292037482.html
- Pearson publisher chapter listing:
  https://www.pearson.com/en-us/pearsonplus/p/9780137549436


### Follow-up source verification — exact Figure 4 construction

A second source check against the full extracted Chapter 3 text confirms the
front waist instruction on printed page 46 (the next page carries Figure 5):

- Figure 3 establishes N, O, and P from strap (#8), side length (#11), and
  the 1 1/4-inch offset; the line from P is directed toward F.
- Figure 4 explicitly defines P–Q as front waist arc (#19) plus 1/4-inch ease,
  less B–F.
- The K–F dart leg is measured. The second leg is drawn from K through Q
  until it equals K–F, and is labelled R.
- The dart point is then placed 5/8 inch from the bust point; the legs are
  redrawn from that point to F and R.
- The waist curves are drawn B–F and R–P.

This refines the earlier audit wording: #19 is not completely unused. The
current engine calculates `frontWaistWidth = frontWaistArc + 0.635` and
uses it for a range/containment check and an internal construction guide.
However, it does not construct Q from the measured P–Q distance, does not
solve R by matching K–F and K–R, and does not use the source's F/R endpoints
to form the final waist curve. Its current front dart intake is estimated
from the bust-minus-waist difference, not derived from the Figure 4
equal-leg construction.

Do not treat the internal line `front-waist-arc-19` as proof of a completed
waist arc or dart. Correct implementation requires a coordinate-level
reconstruction of B, F, K, P, Q, and R and a curve/trueing strategy that
preserves the Figure 3 side construction. The source specifies distances and
construction order; it does not justify replacing P–Q with a guessed
horizontal x-offset or inventing a direction for the bust-point offset.

Required tests after reconstruction:
- P–Q length equals #19 + 0.635 cm − B–F.
- K–R equals K–F within a documented numerical tolerance.
- Both dart legs terminate at F and R after the prescribed bust-point
  redraft, and the dart can be folded/trued without changing seam lengths.
- Altering #19 changes Q/R and the final front waist construction in the
  expected direction, while preserving the Figure 3 P endpoint.
- Verify that front and back side seams can be walked and matched.

Source: Helen Joseph-Armstrong, *Patternmaking for Fashion Design*, Fifth
Edition, Chapter 3, printed pp. 46–47, Figures 3–5. Extracted source text:
https://dokumen.pub/patternmaking-for-fashion-design-fifth-editionpearson-new-international-edition-129202481x-9781292024813-9781292037486-1292037482.html
Pearson publisher listing:
https://www.pearson.com/en-us/pearsonplus/p/9780137549436


## ممیزی و اصلاح نقطه نوک پنس جلو — ۲۴ نوامبر ۲۰۲۶

بازبینی تصویر اصلی شکل ۴ در صفحه چاپی ۴۷ پیش‌نمایش ناشر، ابهام جهت انتقال را برطرف کرد:

- K نقطه سینه مرجع است و روی خط G–B قرار دارد.
- نشانه ۵/۸ اینچ از K در امتداد همان خط به سمت B/کمر قرار می‌گیرد؛ این با دستور فصل چهارم درباره قرارگیری نقطه پنس ۵/۸ اینچ پایین‌تر از bust point نیز سازگار است.
- پیاده‌سازی قبلی از H و جابه‌جایی عمودی استفاده می‌کرد و نادرست بود.
- اکنون نقطه نوک پنس با انتقال ۱٫۵۸۷۵ سانتی‌متر از K به سمت B ساخته می‌شود؛ نه با جابه‌جایی عمودی عمومی.

خط کمکی `front-dart-apex-offset-5-8` برای آزمون طول و جهت انتقال اضافه شد. تست یکپارچه فاصله K تا نوک پنس و جهت آن به سمت کمر را کنترل می‌کند.

در ادامه ممیزی، نقطه نوک پنس به‌عنوان مبدأ دو ساق نهایی در مدل `PatternDart` ثبت شد: ساق اول از نوک جدید به F و ساق دوم از همان نوک به R می‌رسد. خطوط K–F و K–R فقط خطوط مرجع ساخت و برابری طول هستند و نباید با ساق‌های نهایی اشتباه شوند.

این تغییر هنوز به معنی تکمیل مرز نهایی کمر نیست: منحنی‌های B–F و R–P، تا/راست‌کردن واقعی دهانه پنس، اندازه‌گیری طول درز پس از تا و راه‌رفتن پهلوی جلو/پشت همچنان باز هستند.

منبع: Helen Joseph-Armstrong, *Patternmaking for Fashion Design*, Fifth Edition, Chapter 3, printed page 46, Figures 2–4. متن شکل‌ها و ترتیب ساخت در نسخه قابل جست‌وجوی کتاب: https://dokumen.pub/patternmaking-for-fashion-design-fifth-editionpearson-new-international-edition-129202481x-9781292024813-9781292037486-1292037482.html

### منبع تصویری نوک پنس

Pearson preview، *Patternmaking for Fashion Design*, Fifth Edition، صفحه چاپی ۴۷، Figure 4؛ PDF page index 53. منبع تکمیلی درباره نوک پنس ۵/۸ اینچ پایین‌تر از نقطه سینه: Chapter 4، Figure 2، در نسخه قابل جست‌وجوی کتاب.


### اتصال ساق‌های نهایی پنس جلو به نوک اصلاح‌شده — ۲۴ نوامبر ۲۰۲۶

بازبینی کد نشان داد که با وجود محاسبه نوک پنس ۵/۸ اینچ پایین‌تر از K و ساخت نقاط F/R، شیء `PatternDart` هنوز ساق‌ها را از مختصات دهانه تخمینی قدیمی می‌گرفت. بنابراین اصلاح نوک پنس به مدل نهایی پنس منتقل نشده بود.

اکنون در سه مدل زنانه، `PatternDart.legStart` از F و `PatternDart.legEnd` از R ساخته می‌شود و apex همان نوک اصلاح‌شده است. خطوط کمکی K–F و K–R برای ثبت ساخت و آزمون رابطه برابری طول حفظ شده‌اند؛ این دو خط ساق نهایی پنس نیستند.

تست یکپارچه برای هر سه شناسه مدل بررسی می‌کند:
- نوک پنس ۱٫۵۸۷۵ سانتی‌متر از K و در جهت B قرار داشته باشد.
- نقطه K از راهنمای نیم‌فاصله سینه استخراج شود.
- طول‌های K–F و K–R برابر باشند.
- دو انتهای پنس ثبت‌شده در `PatternDart` دقیقاً F و R باشند.

این اصلاح فقط اتصال هندسی داده‌های پنس را درست می‌کند؛ هنوز منحنی کمر، تا/راست‌کردن پنس و طول واقعی درز پس از تا پیاده‌سازی نشده‌اند. تا زمان تکمیل آن‌ها و آزمون نمونه دوخت، هر سه مدل مقدماتی باقی می‌مانند.


## دروازه فنی منحنی کمر و راست‌کردن پنس جلو — ۲۴ نوامبر ۲۰۲۶

### آنچه منبع واقعاً تعیین می‌کند

بازبینی متن شکل ۴ فصل سوم و بخش «Trueing» در پیش‌نمایش ناشر، دو مرحله جدا را مشخص می‌کند:

1. در شکل ۴، خط کمر جلو باید با دو منحنی ملایم B–F و R–P ترسیم شود. منبع برای این دو منحنی شعاع، مختصات کنترل، میزان تحدب یا فرمول بزیه ارائه نمی‌کند؛ بنابراین انتخاب کنترل‌پوینت عددی از روی عبارت «slight curved lines» قابل استناد نیست.
2. راست‌کردن (trueing) یک عملیات پس از ساخت پنس است، نه صرفاً برابرکردن طول دو ساق K–F و K–R. در توضیح عمومی Trueing کتاب، روش این است که پنس بسته و خط درز در وضعیت بسته رسم شود، خط درز ردیابی شود و پس از بازکردن پنس، زیرپنس/امتداد آن روی الگوی باز منتقل شود. در نتیجه خط دوختِ بسته‌شده باید از هندسه واقعی تا به دست آید.

### اثر بر پیاده‌سازی فعلی

- FrontWaistDartConstruction روابط طولی P–Q و K–F/K–R را حل می‌کند؛ این helper منحنی B–F و R–P را تولید نمی‌کند.
- PatternDart محل رأس و دو انتهای ساق را ثبت می‌کند؛ به‌تنهایی عملیات تا، چرخاندن قطعه، محاسبه خط درزِ تاخورده یا ردیابی زیرپنس را انجام نمی‌دهد.
- PatternSegment.CubicBezier و PatternGeometryMetrics ابزار نمایش و اندازه‌گیری منحنی را فراهم می‌کنند، اما وجود این ابزارها مجوز انتخاب دلخواه کنترل‌پوینت یا اعلام true شدن خط کمر نیست.
- ساق‌های نهایی از apex جابه‌جا‌شده به F و R بازترسیم می‌شوند. بنابراین پس از این انتقال، برابر بودن طول apex–F و apex–R الزام منبع نیست؛ برابری ساختی مربوط به K–F و K–R پیش از بازترسیم است.

### معیار پذیرش پیش از تغییر هندسه

1. الگوریتم تا باید جهت خواب پنس را اعمال کند، رأس را به‌صورت لولا حفظ کند و وضعیت بسته‌شده را با تبدیل هندسی قابل بازتولید بسازد.
2. منحنی B–F و R–P باید از یک روش مستند و قابل تنظیم به دست آید؛ تا زمانی که روش معتبر برای شکل‌دهی منحنی در دست نیست، کنترل‌پوینت‌ها نباید حدس زده شوند.
3. پس از تا، طول و پیوستگی خط کمر در وضعیت بسته اندازه‌گیری شود؛ سپس خط ردیابی‌شده به الگوی باز برگردانده و به‌عنوان خط دوخت نهایی ثبت شود.
4. آزمون‌ها باید مختصات قبل/بعد از تا، طول قوس قبل/بعد، پیوستگی در محل F و R، عدم ایجاد شکست در B–F و R–P، و بازگشت‌پذیری عملیات تا را بررسی کنند.
5. در صورت ناتوانی مدل در بازسازی fold/cup/trace، تولید خط کمر نهایی باید متوقف بماند و الگو صریحاً preliminary گزارش شود.

### منابع بررسی‌شده

- Helen Joseph-Armstrong, Patternmaking for Fashion Design, Fifth Edition, Chapter 3, Figure 4: دستور P–Q، ساق‌های پنس، جابه‌جایی نقطه پنس و منحنی‌های ملایم B–F و R–P. متن فصل در پیش‌نمایش ناشر و نسخه قابل جست‌وجو بررسی شد.
- همان کتاب، بخش Patternmaking Essentials for the Workroom، مدخل Trueing، Figure 2a–2c: بستن پنس، رسم خط درز در حالت بسته، ردیابی خط و انتقال آن پس از بازکردن پنس.
- منبع تکمیلی: Threads، 10 Patternwork Skills، بخش True seams with darts: هنگام راه‌رفتن درزی که پنس آن را قطع می‌کند، دهانه پنس از مسیر درز حذف می‌شود و ادامه تطبیق از ساق دوم انجام می‌شود.

پیوندهای منبع:
- Pearson preview (Chapter 3 و بخش Trueing): https://api.pageplace.de/preview/DT0400.9781292037486_A24622054/preview-9781292037486_A24622054.pdf
- Pearson publisher listing: https://www.pearson.com/en-au/media/haxjt4vl/9781292024813.pdf
- Threads: https://www.threadsmagazine.com/2020/08/20/10-patternwork-skills

این بررسی هیچ منحنی یا تاخوردن جدیدی را به موتور اضافه نمی‌کند؛ هدف آن جلوگیری از تبدیل یک عبارت کیفی منبع به هندسه ساختگی است. سه مدل w_blouse، w_shirt و w_tunic تا اجرای واقعی fold/true، کنترل طول درز و دوخت نمونه همچنان مقدماتی هستند.


### ابزار هندسی پایه برای بستن پنس — ۲۴ نوامبر ۲۰۲۶

یک تبدیل دورانی دوبعدی و برگشت‌پذیر به مدل هندسه اضافه شد. قرارداد آن صریح است: ساق متحرک `legEnd` حول رأس پنس می‌چرخد تا روی `legStart` قرار بگیرد. این تبدیل فاصله از رأس را حفظ می‌کند و امکان بازگرداندن نقاط به وضعیت اولیه را دارد.

این ابزار به‌تنهایی عملیات کامل `CUP_PATTERN_AND_TRACE_SEAM` نیست: هنوز مسیر مرزی واقعی کمر به آن متصل نشده، سمت اضافه پنس به‌صورت قطعه‌بندی‌شده تعیین نشده و هیچ منحنی درز جدیدی تولید یا جایگزین نشده است. ازاین‌رو موتور رسم فعلی عمداً بدون تغییر مانده و هیچ الگوی تولیدی با این primitive تغییر نمی‌کند.

تست‌های واحد اضافه‌شده، نگاشت دقیق ساق متحرک روی ساق ثابت، ثابت‌ماندن رأس، حفظ فاصله، برگشت‌پذیری و رد ساق با طول صفر را کنترل می‌کنند. اجرای Gradle در این محیط انجام نشده است؛ این موارد تست‌های افزوده‌شده‌اند، نه تست‌های اجراشده.


### گسترش تبدیل تا به قطعات مرزی و منحنی بزیه — ۲۴ نوامبر ۲۰۲۶

تبدیل صلب پنس اکنون علاوه بر نقطه، روی قطعه خطی و منحنی مکعبی بزیه نیز اعمال می‌شود. برای منحنی بزیه هر چهار نقطه (ابتدا، دو کنترل و انتها) با یک دوران یکسان تبدیل می‌شوند؛ بنابراین شکل منحنی تحت تبدیل صلب حفظ می‌شود و عملیات معکوس آن را بازسازی می‌کند.

محدودیت عمدی: این API هیچ‌گاه خودکار تصمیم نمی‌گیرد کدام قطعه از مرز کمر در سمت اضافه پنس قرار دارد. فراخواننده باید پس از تعیین توپولوژی و محل اتصال دهانه پنس، فقط قطعات متعلق به سمت متحرک را انتخاب کند. اعمال تبدیل به کل لبه یا کل قطعه می‌تواند هندسه را خراب کند و در این تغییر انجام نشده است.

تست جدید، نگاشت ابتدای منحنی روی ساق ثابت، بازسازی نقاط کنترل و انتهای منحنی پس از بازکردن، و حفظ فاصله تحت دوران را بررسی می‌کند. اجرای Gradle همچنان انجام نشده است.

## تکمیل منبعی جهت خواب و راست‌کردن پنس کمر — ۲۴ نوامبر ۲۰۲۶

در این نوبت، متن پیش‌نمایش رسمی Pearson از کتاب *Patternmaking for Fashion Design*، ویرایش پنجم، مستقیماً بررسی شد؛ بنابراین این نکته دیگر فقط بر نسخه‌های متنی ثالث متکی نیست.

### قواعدی که منبع صریحاً مشخص می‌کند

- در مدخل «Direction of Dart Excess» در صفحه چاپی ۱۰، اضافه پنسِ واقع در خط کمر به سمت مرکز جلو یا مرکز پشت تا می‌شود.
- اضافه پنس روی پشت قطعه الگو و سمت پشت پارچه قرار می‌گیرد.
- اضافه پنسِ تاخورده باید شکل درزی را دنبال کند که روی آن می‌خوابد؛ در غیر این صورت پنس هنگام دوخت می‌پیچد.
- در تمرین پنس کمر فصل چهارم، دستور تکمیلی می‌گوید هنگام تا، الگو باید به شکل سه‌بعدیِ ملایم «کاپ» شود و خط درز در عرض پنس در ناحیه کمر ردیابی شود. سپس پنس باز می‌شود و خط ردیابی‌شده روی الگوی باز منتقل می‌شود.
- بنابراین، تبدیل دورانی دوبعدی به‌تنهایی فقط چرخش صلب یک ناحیه را مدل می‌کند؛ عملیات «کاپ‌کردن» شکل سه‌بعدی پارچه و ردیابی خط درز را به‌تنهایی بازسازی نمی‌کند.

### اثر بر مدل فعلی TailorPro

در سه مدل پایه، foldDirection = TOWARD_CENTERLINE و excessSide = BACK_SIDE_OF_PATTERN با جهت عمومی اعلام‌شده در منبع سازگارند. بااین‌حال این metadata به معنی اجرای واقعی تا نیست.

PatternDartFoldTransform فعلی یک دوران صلب دوبعدی است که legEnd را روی legStart می‌نشاند. این primitive:
- جهت کلی خواب پنس را به‌عنوان سیاست انتخاب نمی‌کند؛
- تعیین نمی‌کند کدام بخش از مرز کمر باید حرکت کند؛
- کاپ‌کردن سه‌بعدی کاغذ/پارچه را شبیه‌سازی نمی‌کند؛
- خط درزِ ردیابی‌شده را تولید نمی‌کند.

پس اتصال مستقیم آن به تمام نقاط یا کل منحنی کمر نادرست است. مرحله بعد باید مسیر کمر را در دو سوی ساق‌های پنس به‌صورت توپولوژی صریح نگه دارد، قطعه متحرک را جدا کند، و نتیجه «ردیابی در حالت بسته» را به‌عنوان یک مسیر مستقل و قابل بازبینی ثبت کند. اگر شبیه‌سازی دوبعدی نتواند اثر کاپ‌کردن را تعیین کند، مسیر نهایی باید به‌عنوان نیازمند trueing دستی/نمونه‌دوزی باقی بماند؛ نباید با یک منحنی بزیه حدسی جایگزین شود.

### منابع رسمی و تکمیلی

- Helen Joseph-Armstrong, *Patternmaking for Fashion Design*, Fifth Edition, Pearson, Chapter 1, printed p. 10: تعریف trueing و مراحل بستن پنس، رسم خط درز، ردیابی و بازکردن پنس. پیش‌نمایش رسمی Pearson:
  https://api.pageplace.de/preview/DT0400.9781292037486_A24622054/preview-9781292037486_A24622054.pdf
- همان کتاب، Chapter 4, printed pp. 85–86، تمرین پنس کمر و دستور کاپ‌کردن الگو و ردیابی خط درز در وضعیت تاخورده. پیش‌نمایش رسمی Pearson، فصل چهارم از صفحه چاپی ۸۳ آغاز می‌شود.
- همان کتاب، Chapter 3, printed pp. 46–47، ساخت نقاط B/F/P/Q/R و خطوط کمر B–F و R–P؛ این منبع منحنی‌ها را «ملایم» توصیف می‌کند اما شعاع یا کنترل‌پوینت عددی نمی‌دهد.

این یافته، قرارداد جهت تا را روشن می‌کند اما کمبود هندسه مرزی واقعی و محدودیت کاپ‌کردن را برطرف نمی‌کند. تا وقتی مسیر کمر واقعی، تا/ردیابی معتبر، کنترل طول درز و دوخت نمونه تکمیل نشده‌اند، w_blouse و w_shirt و w_tunic همچنان مقدماتی‌اند.


## ممیزی اتصال کاتالوگ لباس، تاریخچه مشتری و ورودی موتور — ۲۵ نوامبر ۲۰۲۶

این ممیزی مسیر واقعی انتخاب مدل تا ورودی موتور را در شاخه `setup/android-foundation` دنبال کرد. نتیجه، چند محدودیت مهم در کنار مسیر ثبت داده نامتقارن را روشن می‌کند.

### فیلدهای نمایش‌داده‌شده برای سه مدل پایه

- `MeasurementCatalog.fieldsFor(garment)` فقط کلیدهای موجود در `garment.measurementKeys` را به تعریف فیلد تبدیل می‌کند؛ خودش هیچ فیلد چپ/راست یا الزام جلسه‌ای اضافه نمی‌کند.
- `GarmentCatalog.measurementsFor` برای `w_blouse`، `w_shirt` و `w_tunic` مجموعه `nativeBlouseMeasurements` را برمی‌گرداند.
- این مجموعه هنوز از کلیدهای legacy تک‌مقداری مانند `FRONT_SHOULDER_SLOPE`، `BACK_SHOULDER_SLOPE`، `SHOULDER_LENGTH`، `FRONT_STRAP` و `SIDE_LENGTH` استفاده می‌کند. کلیدهای مستقل `*_LEFT` و `*_RIGHT` در این مجموعه نیستند.
- بنابراین وجود اندازه‌های دوطرفه در دفتر عمومی اندازه‌گیری به معنی نمایش یا الزام آن‌ها در فرم اندازه‌گیری مدل پایه نیست. فرم مدل، بر اساس کاتالوگ لباس، فعلاً ورودی‌های scalar را مطالبه می‌کند.

### رفتار واقعی ادغام تاریخچه

- صفحه محاسبه متراژ، اندازه‌های ثبت‌شده مشتری را با `CustomerPatternDraftAdapter.mergeHistory` ادغام می‌کند؛ ورودی تابع، فهرست رکوردهای `detailedValues()` از جدید به قدیم است.
- تابع با پیمایش معکوس و بازنویسی کلیدها، برای هر کلید آخرین مقدار موجود را برمی‌گزیند؛ کلیدهای غایب در رکورد جدید از رکورد قدیمی‌تر باقی می‌مانند.
- این رفتار عمداً اجازه می‌دهد مقادیر قدیمی و جدید در یک map واحد جمع شوند. چون رکوردها شناسه/زمان مستقل دارند اما شناسه جلسه مشترک، نسخه اندازه‌گیری یا قاعده تازگی کل مجموعه ندارند، map حاصل الزاماً نماینده یک جلسه اندازه‌گیری واحد نیست.
- این map ادغام‌شده در وضعیت فعلی مستقیماً برای پیش‌پرکردن مقادیر صفحه و سپس ورودی `CustomerPatternDraftAdapter.draft` استفاده می‌شود. پس اختلاط زمانی صرفاً یک قابلیت بالقوه نیست؛ مسیر فعلی UI آن را مصرف می‌کند.
- کاربر می‌تواند بعضی فیلدها را ویرایش کند و فقط کلیدهای بدنی ویرایش‌شده را در رکورد جدید ذخیره کند؛ در نتیجه رکورد تازه نیز ممکن است ناقص باشد و ادغام بعدی همچنان به مقادیر قدیمی متکی شود.

### مرز داده‌های legacy و JSON

- جدول `measurements` ستون‌های متنی legacy و ستون `measurement_values` را هم‌زمان نگه می‌دارد.
- `TailorMeasurement.detailedValues()` برای هر کلید، مقدار عددی معتبر JSON را بر ستون legacy ترجیح می‌دهد؛ اگر کلید در JSON غایب یا نامعتبر باشد، مقدار legacy متناظر را parse می‌کند. این fallback مانع پنهان‌شدن مقدار سالم قدیمی به‌وسیله JSON ناقص/خراب می‌شود.
- ذخیره رکورد توسعه‌یافته، JSON را از map کلیدهای enum می‌سازد و ستون‌های legacy مشترک را نیز پر می‌کند. مسیر ذخیره legacy نیز JSON متناظر برای کلیدهای مشترک می‌سازد.
- مهاجرت فایل دیتابیس plaintext از مسیر export دیتابیس انجام می‌شود؛ در کد بررسی‌شده تبدیل جداگانه‌ای برای ساخت شناسه جلسه، schema اندازه‌گیری یا تکمیل کلیدهای نامتقارن وجود ندارد. داده legacy نباید به‌عنوان جلسه کامل یا اندازه دوطرفه تفسیر شود.

### اثر بر اعتبار الگوسازی

- `CustomerPatternDraftAdapter.requiredKeys` هنوز کلیدهای scalar را الزام می‌کند و کلیدهای مستقل چپ/راست را در الزامات خود ندارد.
- `draft` پس از کنترل همین کلیدها، map را به `PatternDraftingEngine.draftBasicBlouse` می‌دهد؛ بنابراین مقادیر نامتقارن فعلی نه شرط پذیرش موتور هستند و نه ورودی هندسه مستقل آن.
- تا زمان تعریف قرارداد جلسه اندازه‌گیری و اتصال آگاهانه موتور به آن، نباید مقدار scalar قدیمی را به هر دو سمت کپی کرد یا ادغام تاریخچه را معادل یک اندازه‌گیری هم‌زمان دانست.

### تصمیم معماری پیشنهادی؛ هنوز پیاده‌سازی نشده

1. یک موجودیت جلسه مستقل با شناسه، زمان، نسخه قرارداد اندازه‌گیری، روش و شرایط ثبت تعریف شود؛ هر مقدار اندازه به جلسه و کلید دقیق خود متصل باشد.
2. اندازه‌های چپ/راست به‌عنوان کلیدهای مستقل حفظ شوند و برای مدل‌هایی که به آن‌ها نیاز دارند، جفت‌های لازم در همان جلسه اعتبارسنجی شوند.
3. انتخاب ورودی الگوسازی باید صریح باشد: یک جلسه کامل انتخاب شود یا کاربر با آگاهی از تفاوت زمان، ترکیب چند جلسه را تأیید کند. ترکیب ضمنی و بی‌هشدار نباید مبنای تولید الگو باشد.
4. رکوردهای legacy به‌عنوان داده قدیمی/ناقص قابل مشاهده باقی بمانند؛ برایشان سمت، روش یا جلسه ساختگی تولید نشود.
5. پیش از هر تغییر دیتابیس، migration برگشت‌پذیر، import/export، ویرایش رکورد و سازگاری صفحه‌های موجود باید جداگانه آزموده شوند.

این تغییر فقط مستندسازی وضعیت مشاهده‌شده و تصمیم معماری است؛ هیچ رفتار دیتابیس، فرم یا موتور الگوسازی در این commit تغییر نکرده است.
