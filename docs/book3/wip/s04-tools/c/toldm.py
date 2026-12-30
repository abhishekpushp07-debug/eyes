PACKAGE="studio"
FILES={"c":"studio/script/model/story/WallClock.kt"}
CUTS=[("nothing stays as he left it","c","shifts + earlier.shifts","if ({on}) shifts else shifts + earlier.shifts"),
("the story takes back what he set","c","shifts + earlier.shifts","if ({on}) earlier.shifts + shifts else shifts + earlier.shifts"),
]
