// Generated from P46.04 and P46.05 by test/GenerateSchema.kt. Synthetic registry only.
export const languages = ["En", "Hi"]
export const shapes: Record<string, boolean | string[] | [number, number]>[] = [
  {
    title: ["SampleA", "SampleB"],
    episode: [1, 255],
    kind: ["began"],
  },
  {
    title: ["SampleA", "SampleB"],
    episode: [1, 255],
    kind: ["ended"],
    lengthBucket: [0, 7],
  },
  {
    title: ["SampleA", "SampleB"],
    episode: [1, 255],
    kind: ["answered"],
    ordinal: [1, 4095],
    skill: ["Choose", "Proof", "Search", "Clock", "Compare", "Cross", "DayPage", "MarkWords", "Gather", "Details", "Perform", "Deadline", "PlaceChoice", "Loupe", "Lists", "Case", "Stream"],
    missBucket: [0, 3],
    hintSteps: [0, 15],
    usedOptions: true,
    timeBucket: [0, 7],
  },
  {
    title: ["SampleA", "SampleB"],
    episode: [1, 255],
    kind: ["decision"],
    ordinal: [1, 4095],
    option: [0, 255],
  },
  {
    title: ["SampleA", "SampleB"],
    episode: [1, 255],
    kind: ["comfort"],
    setting: ["Captions", "HighContrast", "ReducedMotion"],
  },
]
