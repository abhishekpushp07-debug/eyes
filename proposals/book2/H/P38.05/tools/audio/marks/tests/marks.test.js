const test = require("node:test");
const assert = require("node:assert/strict");
const { propose, binding } = require("../marks.js");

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
