# Aiming a proof

Keep P26.11 and P31.03 alongside this folder. Run `bash check.sh LIB CORE BASE` with the Kotlin 2.5.0 compiler jars,
JUnit 4.13.2 and Hamcrest 1.3 in LIB, JDK 21. Both binders use the same delivery graph.

Supply the full control flow from lowering, the validated default message, and resolved cards with stable
instruction IDs. Distinguish message and event selectors. Resolve an anchor in the current thread.
A skipped event must have a bypass edge. The host checks that the proof is still open and the swiped
card is visible, then uses destination for acceptance and pin placement.

Synthetic compiler checks only. Real Tomlj, real mail rendering, animation, chapter fixture and full proof
dispatch remain open.

CORE is serialization core 1.10.0 and BASE the pinned technical tree used by P31.03.
Apply the choice key patch after AnsweredBy.patch. Example decoded value is `event("card")`.
Pass the normal resolved choice lookup to proofAims, returning null for non-proofs.
The test uses positioned synthetic values at the TOML boundary and the original BindingFile reader.
Full lowering, swipe routing and default-anchor validation on a real episode remain open.

For P32.03 pass the standing-card resolver as resolveExtra. Only pin selectors reach it,
after checking proof identity and the primary message. It must bind against the same order,
site and card inventory. A null result rejects the selector. A resolver error retains the
source position of the choice. A different card at the default instruction is ambiguous,
even on proofs without an extra aim. Repeated identical inventory entries remain valid.
