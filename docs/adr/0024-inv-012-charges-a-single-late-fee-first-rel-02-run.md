# 0024. INV-012 charges a single late fee (first REL-02 run)

**Status:** accepted

## Decision
An invoice gets one late fee, not one per monthly run. INV-012 now applies to "an issued invoice that is still unpaid 30 days after issue and has not been charged a late fee yet". The glossary gains `invoice.late_fee_applied` (boolean, `Invoice.lateFeeApplied`).

The compiled Given adds `invoice.late_fee_applied = false`. The compiled Then adds `invoice.late_fee_applied = true`, because without it nothing would stop the second fee. The business Then still reads "a 5% late fee is added".

## The run
Done by hand in REL-02 order on 2026-12-15:

| Step | Result |
|---|---|
| 1. Spec and glossary changed and approved | commit `96b11c4`; `olli check` passes |
| 2. Test group regenerated, run against the old code | **Red:** does not compile, `Invoice` has no `lateFeeApplied` |
| 3. Glossary term added to the domain, without behaviour | **Red:** 3 of 8 tests fail: fee remembered, already charged, charged once over several runs |
| 4. Behaviour added in `Invoice` | **Green:** 8 of 8 pass, coverage gate met |

## Lessons for automating REL-02
- `olli check` stayed green between steps 1 and 2, although the tests no longer matched the spec. Links alone cannot show that a test group is stale. Provenance with input hashes (REL-04) can.
- A compile error is a weak red: it says nothing about behaviour. Adding the new glossary term to the domain first gave a meaningful one. TEST-05 should tell the two apart.
- Five tests passed while the group was red, because that behaviour had not changed. "The group must fail" has to mean at least one test fails, not all of them.
- Step 4 only ran the example's own build. Two of Olli's tests had the size of the example spec and glossary hard-coded, and failed in the next full build. They no longer depend on it. A row is only done when the whole build is green, not just its own test group.

## Not covered
The architecture and mutation gates named in REL-02 do not exist yet (CODE-02, TEST-06).
