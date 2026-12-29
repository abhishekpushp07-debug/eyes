package studio.script.model.ir

import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.World
import studio.kernel.Outcome

class EpisodePack(val reduce: (World, Input) -> Outcome<Step>)
