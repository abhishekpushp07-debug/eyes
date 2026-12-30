PACKAGE="studio"
FILES={"e":"studio/script/compiler/emit/Emitter.kt","t":"studio/script/compiler/resolve/MediaTags.kt","a":"studio/script/compiler/film/FairAnswer.kt"}
CUTS=[("any length will do","t","media.seconds <= most","({on} || media.seconds <= most)"),
("ninety is too long","t","media.seconds <= most","media.seconds <= most - (if ({on}) 1 else 0)"),
("a draft with it is refused","t","Severity.WARNING, told","if ({on}) Severity.ERROR else Severity.WARNING, told"),
("a release lets it through","e","if (release && code","if ({off} && release && code"),
("whole seconds are counted","a","strip.frameOf(it, size.frames)","(if ({on}) it * size.fps else strip.frameOf(it, size.frames))"),
]
