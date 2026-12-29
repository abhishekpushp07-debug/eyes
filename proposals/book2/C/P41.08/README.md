# P41.08 · Never by colour alone

Isolated proposal for `studio.ui.kit.color`. From here, using a JDK and Kotlin 2.x, run

```sh
kotlinc *.kt ../P41.07/{ContrastCheck,HighContrast}.kt -include-runtime -d /tmp/meaning.jar
java -jar /tmp/meaning.jar
```

## Evidence and scope

Run `MeaningPairs.audit` once per theme and override configuration. Supply one ordered
sample per observed use with two final, composited 24-bit sRGB colours and the actual
`TokenNames` set. The seven table entries propose state-to-token assignments. Names for
tokens and the Check, DoubleCheck, Pin, PinFilled and Close icons were checked against
`ui/kit` at `5318a2bce38e7d2a08aaed51390d89613e977155`. The remaining cue IDs refer
to distinct visible labels for each lane, inbox state, call state and speaker.

Create fresh sample objects on each capture, including after theme, bold, layout
or page changes. Store `VisibleCues(sample, firstId to secondId)` only when
the reviewed golden confirms both visible cues in order. Return that stored
record unchanged. A review of an equal sample from an older capture cannot
approve the current one.
A missing or different witness takes the colour path. An empty diagnostics list requires
complete unique coverage, known tokens, valid samples, and a cue match or sufficient
distance for every simulation. A new site, even one reusing known tokens, fails the lint.

The test collapses each state pair to the same P41.07 text colour, injects synthetic
cue observations and then removes them. It exercises the distance path separately
with text and surface samples from all four palettes. The inventory lint checks input
records only. Production extraction of semantic uses, further state combinations,
reviewed goldens, Compose capture and the Android module checks are still open.
No adoption or phase acceptance is implied.

## Calculation and provisional cutoff

Decode sRGB, apply the [Machado, Oliveira and Fernandes model][paper] using
[severity 1.0 coefficients][coeff] in linear light, clamp channels and measure Euclidean
distance in [Oklab][ok]. The tritan matrix approximates tritanomaly. None of the
simulations substitutes for user testing.

The proposed minimum of **0.25 ΔE OK** is a conservative local choice for colour-only
states. It rejects even saturated red versus green (Deutan distance 0.222155).
Against black the minimum distance rounds to 0.247759 for `#212121` (fails) and
0.251965 for `#222222` (passes). Compare unrounded values. This threshold needs
design review and makes no WCAG compliance claim.

[paper]: https://profs.ic.uff.br/~laffernandes/content/publications/journal/2009_tvcg_15%286%29/machado_oliveira_fernandes-tvcg-15%286%29-2009-corrected.pdf
[coeff]: https://rdrr.io/cran/palettecore/src/R/cvd.R
[ok]: https://bottosson.github.io/posts/oklab/
