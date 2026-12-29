PACKAGE="studio"
FILES={"t":"studio/script/compiler/resolve/MediaTags.kt","a":"studio/script/compiler/film/FairAnswer.kt"}
CUTS=[("any length will do","t","media.seconds <= most","({on} || media.seconds <= most)"),
("ninety is too long","t","media.seconds <= most","media.seconds <= most - (if ({on}) 1 else 0)"),
("it is only a warning","t","Severity.ERROR, told","if ({on}) Severity.WARNING else Severity.ERROR, told"),
("whole seconds are counted","a","strip.frameOf(it, size.frames)","(if ({on}) it * size.fps else strip.frameOf(it, size.frames))"),
]
