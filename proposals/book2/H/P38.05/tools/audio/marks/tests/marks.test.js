const test = require("node:test");
const assert = require("node:assert/strict");
const { propose, binding, restore, frameDurationMs } = require("../marks.js");

test("five synthetic bursts land within 30 ms and four cannot export", () => {
  const rate = 48000;
  const data = new Float32Array(rate * 3);
  const expected = [120, 623, 1080, 1670, 2390];
  for (const start of expected) {
    for (let i = 0; i < 9600; i++) data[start * 48 + i] = 0.5 * Math.sin(2 * Math.PI * 400 * i / rate);
  }
  const marks = propose([new Float32Array(data.length), data], rate, 200);
  assert.equal(marks.length, 5);
  marks.forEach((m, i) => assert.ok(Math.abs(m - expected[i]) <= 30));
  assert.equal(binding(marks.slice(1), 5, 3000), null);
  assert.equal(binding(marks, 5, 3000), "marks = [120, 623, 1080, 1670, 2390]");
});

test("only longer silence splits lines, no terminal or silent marks", () => {
  assert.deepEqual(propose([[1, 0, 0, -1, 0, 0, 0, 1, 0, 0, 0]], 1000, 2), [0, 7]);
  assert.deepEqual(propose([[0, 0.001, 0]], 1000, 1), []);
  assert.throws(() => propose([[1]], 1000, NaN));
});

test("binding requires nonempty ordered integer starts inside the file", () => {
  for (const times of [[], [-1], [1, 1], [2, 1], [0, 20], [0.2], [NaN]]) {
    assert.equal(binding(times, times.length, 20), null);
  }
  assert.equal(binding([0, 19], 2, 20), "marks = [0, 19]");
});

test("saved field round trips with the download newline and rejects a changed clip or line count", () => {
  const starts = [0, 10, 299];
  const saved = binding(starts, 3, 300) + "\n";
  assert.deepEqual(restore(saved, 3, 300), starts);
  assert.equal(restore(saved, 2, 300), null);
  assert.equal(restore(saved, 3, 299), null);
});

test("restoring never coerces invalid TOML or drops unrelated fields", () => {
  for (const value of ["", "0", "0,0", "2,1", "-1,2", "01,2", "0,1e1", "0,2.5", "0,\u00a010", "0,\n10", ",2", "2,",
                       "0,9007199254740992", "1,2]\nother = [3"]) {
    assert.equal(restore("marks = [" + value + "]", 2, 1e18), null);
  }
});

test("downloaded timing belongs to the encoded take, even with identical durations", () => {
  const a = "ab".repeat(32), b = "ac".repeat(32);
  const saved = binding([10, 50], 2, 100, a);
  assert.equal(saved, "marks = [10, 50] # sha256=" + a);
  assert.deepEqual(restore(saved + "\r\n", 2, 100, a), [10, 50]);
  assert.equal(restore(saved, 2, 100, b), null);
  assert.equal(restore(saved, 2, 100), null);
  assert.equal(restore(saved.split(" #")[0], 2, 100, a), null);
  assert.equal(restore(saved + "0", 2, 100, a), null);
  assert.equal(binding([10, 50], 2, 100, "bad"), null);
});

test("export and restore exclude the end but keep a one-frame tail", () => {
  const digest = "aa".repeat(32);
  for (const [sampleRate, length, mark] of [[48000, 96336, 2007], [48000, 48048, 1001], [44100, 5292, 120]]) {
    const saved = "marks = [" + mark + "] # sha256=" + digest;
    for (const offset of [-1, 0, 1]) {
      const duration = frameDurationMs({ length: length + offset, sampleRate });
      if (offset === 0) assert.equal(duration, mark);
      assert.equal(binding([mark], 1, duration, digest), offset > 0 ? saved : null);
      assert.deepEqual(restore(saved, 1, duration, digest), offset > 0 ? [mark] : null);
      assert.ok(binding([mark - 1], 1, duration));
    }
  }
});

test("copy keeps the download identity and clears on edits or take changes", async () => {
  const fs = require("node:fs");
  const vm = require("node:vm");
  const html = fs.readFileSync(require.resolve("../index.html"), "utf8");
  const fields = Object.fromEntries([...html.matchAll(/id="(\w+)"/g)].map(([, id]) => [id, { value: "" }]));
  fields.wave.getContext = () => ({ clearRect() {}, fillRect() {} });
  Object.assign(fields.list, { add() {}, focus() {}, selectedIndex: -1 });
  const document = { getElementById: id => fields[id], addEventListener() {} };
  // Only a clock and inert tokens. No audio or decoder required.
  class AudioContext {
    decodeAudioData() { return { length: 96721, sampleRate: 48000, numberOfChannels: 0 }; }
  }
  const crypto = require("node:crypto");
  vm.runInNewContext(fs.readFileSync(require.resolve("../marks.js"), "utf8"), {
    document, AudioContext, crypto: crypto.webcrypto, Option: class {}, cancelAnimationFrame() {}
  });
  const load = token => fields.audio.onchange({ target: { files: [{ arrayBuffer: () => Buffer.from(token) }] } });
  fields.lines.value = "one";
  await load("first");
  fields.seek.value = "2015";
  fields.tap.onclick();
  const copied = fields.output.value;
  const digest = crypto.createHash("sha256").update("first").digest("hex");
  assert.equal(copied, "marks = [2015] # sha256=" + digest);
  assert.equal(fields.legacy.value, "marks = [2015]");
  fields.remove.onclick();
  assert.equal(fields.output.value, "");
  fields.saved.value = copied;
  fields.restore.onclick();
  assert.equal(fields.output.value, copied);
  await load("second");
  assert.equal(fields.output.value, "");
  assert.equal(fields.legacy.value, "");
  fields.saved.value = copied;
  fields.restore.onclick();
  assert.equal(fields.export.disabled, true);
  assert.equal(fields.output.value, "");
});
