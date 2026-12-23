# Kotlin conventions

Review public contracts first. For multiline declarations, the examples show just the relevant fragment.

| Rule | Good | Bad |
| --- | --- | --- |
| Close each finite set with a sealed interface and data members. | `sealed interface Input` with `data object Stop : Input` and `data class Send(val text: String) : Input` | `interface Input` with `class Stop : Input` |
| Cover every member explicitly so new cases require a decision. | `when (input) { Stop -> end() ; is Send -> deliver(input) }` | `when (input) { Stop -> end() ; else -> idle() }` |
| Give each kind of id its own value class. | `@JvmInline value class PinId(val value: String)` | `typealias PinId = String` |
| Keep Any out of public signatures. | `fun dispatch(input: Input)` | `fun dispatch(input: Any)` |
| Declare a type for structured data. | `fun load(): TitleManifest` | `fun load(): Map<String, Any>` |
| Pass typed ids across public boundaries. | `fun open(id: PinId)` | `fun open(id: String)` |
| Return Outcome for fallible work. Reserve null for ordinary absence. | `fun parse(text: String): Outcome<Pin>` | `fun parse(text: String): Pin?` |
| Share behavior through composition. | `class Sender(private val journal: Journal)` | `class Sender : Journal()` |
| Require two implementations for an interface unless Part 4 names a port. | `class Lexicon` | `interface Lexicon` with only `class LexiconImpl : Lexicon` |
| Extract an abstraction when a second use proves the need. | `fun save(world: World)` for one record type | `interface Repository<T>` for one record type |

## Checks

Run `./gradlew ktlintCheck detekt` before review. The public signature rule examines declared types,
including nested generic arguments. Reviewers check inferred contracts, closed sets, ports and the
second use. See [Part 4](architecture.md) for named ports and [the laws](laws.md) for the design constraints.
