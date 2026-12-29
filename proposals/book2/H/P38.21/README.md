# P38.21 · Synthetic audio timeline checks

Run from the H checkout root with JDK 21. Set `LIB` to the existing directory
of Kotlin 2.5.0 compiler and runtime jars, coroutines 1.11.0, JUnit 4.13.2
and Hamcrest 1.3. It defaults to `lib`. Use a separate local D checkout at
`0bda00b4d7e63c5ae561252f86f982dadd887ef0` under `pinned`, or set
`CALL_AUDIO` to its file at the following relative path.

`proposals/book2/D/P28.12/media/src/main/kotlin/studio/media/call/CallAudio.kt`

```bash
bash proposals/book2/H/P38.21/check.sh
```

The script uses the pinned D/P28.12 call source, H/P38.09 mix table, H/P38.13
line player and H/P38.06 marks declaration without serialization. Keep the
stand-ins in `checks` out of production. They supply an asset ID, band, buses
and a 12 dB speaking attenuation with a 200 ms ramp.

The two synthetic routes play a note and a recording. Each uses two marked
lines and two cue slots. Each row records virtual milliseconds, bus, ID,
linear gain and ramp milliseconds. The assumed 60 Hz clock permits 16 whole
milliseconds of drift in either direction per request. Compare the remaining
text and request order exactly. A mismatch shows the first line number and
both values. Review any intended change before editing the fixture by hand.

The real P38.19 mini route, host staging, engine wiring, clock and canonical
mini-day1 and mini-day2 goldens remain open. These checks play no audio and
make no integration, device or gate claim.
