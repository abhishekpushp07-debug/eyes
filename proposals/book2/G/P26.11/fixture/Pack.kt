package studio.script.model.ir

import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.World

class PackHeader(val contentHash: String)
class EpisodePack(val header: PackHeader = PackHeader("fixture"), val reduce: (World, Input) -> Step?)
