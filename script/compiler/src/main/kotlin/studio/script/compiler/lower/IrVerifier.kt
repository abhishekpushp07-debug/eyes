package studio.script.compiler.lower

import studio.kernel.Problem
import studio.script.model.Cast
import studio.script.model.ir.EpisodePack

public object IrVerifier {
    public fun verify(
        pack: EpisodePack,
        cast: Cast,
    ): List<Problem> =
        studio.script.model.ir.IrVerifier
            .verify(pack, cast)
}
