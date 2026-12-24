# PART 0: Read this first

> This is Book 1 of 4, not the complete plan. More phases and pockets follow.

## Owner's note (Abhishek ke liye)

- Yeh kitaab Astra 6.3 ke liye likhi gayi hai, isliye angrezi me hai. Aapko sirf yeh panna, Part 1 aur har phase ka pehla box (goal, after, gate, owner) padhna hai.
- Hum ek game nahi, ek **studio** bana rahe hain: engine alag, game alag. Tareekh pehla game hai. Naya game laana ho to `titles/` me naya folder banega; engine ka code nahi badlega (Law 1).
- Har pocket ek chhota kaam hai jiske saath uski jaanch likhi hai. Pocket tabhi "done" hai jab jaanch chal kar pass ho. Astra ka "ho gaya" kehna kaafi nahi hai; `./gradlew gate` ka hara hona kaafi hai.
- Jahan **DEV** likha hai, wahan asli phone chahiye. Woh kaam aapko ya kisi device wale ko karna hoga. Astra use fake nahi karega; ledger me "pending-device" likhega.
- Aapke 6 faisle is kitaab me pending hain: (1) app ka naam aur applicationId, (2) tasveerein aur awaazein kaun banayega (art brief aur voice brief Phase 6 me nikalta hai), (3) har kirdaar ki 2-3 "brush-off" lines likhni hain (kahani ka kaam, builder ka nahi), (4) bible me likha kanooni review kisi criminal lawyer se, (5) Episode 1 ke review sheet par haan ya na, (6) phone par teen chhote test chala kar number batana.
- Scripts (`e1.txt` se `e6.txt`) ko builder kabhi nahi badlega. Kahani aapki hai.

## How to use this book

- Give Astra the repository and the starter pack that ships with this book (`AGENTS.md`, `docs/`, `titles/_fixtures/`, `tools/reference/`). Astra should open one phase file at a time from `docs/book1/`, not this whole PDF.
- Pockets are executed in order. A pocket states an outcome, a contract and checks. It does not dictate the steps: OpenAI's own guidance for GPT-6 Astra is to remove step-by-step recipes and define completion instead, so that is how every pocket is written.
- Tier U means: run this pocket in Astra's strongest setting (Ultra or persistent reasoning). Tier S means standard effort is enough. Book 1 has more U pockets than later books because foundations are unforgiving.

# PART 1: The product in one page

- **What the player gets.** A phone. It belongs to a character. Messages arrive, people type, groups form, things are deleted. The player reads, replies, saves evidence, catches lies by showing the right evidence against the right line, and lives with choices that cannot be undone. Tareekh is the first story told this way: sixteen episodes, eight endings.
- **What we build.** Three things, kept apart. (1) An **engine** that can play any such story: pure Kotlin, no Android, deterministic. (2) A **phone**: the Android app that performs what the engine decides, smooth at 120 Hz, small to download. (3) **Titles**: games as data. A title is a folder of scripts, cast, bindings and media compiled into packs.
- **Three promises.** *Butter*: every screen has a frame and memory budget with a test (Part 6). *Suspense*: timing, sound, vibration and notifications are engineered, measurable and tunable per title without a build (Phase 9, 15, 23). *Small*: no game engine, no Material library, no bundled fonts, system emoji, code-drawn icons; a base download target of 15 MB.
- **2D and 3D.** The phone interface is Jetpack Compose. Effects (blur, grain, depth parallax on photographs) are shaders with automatic fallbacks. Real-time 3D is Google Filament, used where it earns its bytes: turning a piece of evidence in your hand now, and in later books whole places. Both sit behind interfaces so a title can use them or not.
- **What "done" means for Book 1.** On a real phone: open the Studio hub, pick Tareekh, play Episode 1 from the first notification to the last lock-screen line at the budgets of Part 6; Episodes 2 to 6 playable in fallback form; a second tiny game created from the template without changing a line of engine code; a robot player that has completed 24,000 playthroughs with no dead end.

# PART 2: What a title is

- **Studio** is the app and the tools. **Title** is one game. A title has **seasons**; a season has **episodes**. A compiled episode is a **pack**.
- A title supplies: story scripts in the script language of Part 7; `cast.toml` (who can speak, how each one types); `title.toml` (its own words for engine concepts, its apps and their labels, meters, card series, pacing numbers, the look of its phone); optional bindings that turn chosen moments into richer interactions; media; and its own content rules.
- The engine supplies everything else: how a conversation scrolls, how a pin is saved, how a lie is challenged, how a save is written. It contains no word of any story.
- **Vocabulary is the hinge.** Tareekh calls its tools GHADI, COMPARE, TALAASH and JIRAH and its notebook app Khata. Those words exist only in Tareekh's manifest, mapped to the engine's surface kinds `clock`, `compare`, `search`, `cross` and app kind `ledger`. Another title can call them anything.
- **Two levels of polish.** *Level 0*: an episode plays from its script alone; every choice appears as a decision sheet. *Level 1*: a binding file upgrades moments (swipe on this message, tap the difference in these two photographs). A new episode is playable the day its text arrives and is polished afterwards.
- **Extension by plugin, not by fork.** New kinds of app, tool surface or message are added through three registries (Part 4.8). Titles enable them by name.
