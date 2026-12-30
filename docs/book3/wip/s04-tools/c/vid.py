PACKAGE="studio"
FILES={"p":"studio/engine/query/MediaPreviews.kt","j":"studio/engine/query/MediaProjection.kt","n":"studio/engine/director/Notice.kt"}
CUTS=[("the list and the quote do not know a film","j",'"video" -> PreviewMedia','(if ({on}) "" else "video") -> PreviewMedia'),
("the notice does not know a film","n",'"video" -> {','(if ({on}) "" else "video") -> {'),
("a film without its length","j","PreviewMedia.Video(body.ms())","PreviewMedia.Video(if ({on}) 0 else body.ms())"),
("the notice loses the length","n","PreviewMedia.Video(body.length()","PreviewMedia.Video((if ({on}) 0 else body.length())"),
("the notice does not take the title's words","n","MediaPreviews(words(lexicon))","MediaPreviews(words(if ({on}) emptyMap() else lexicon))"),
("a film has the sign of an attachment","p",'detail("video"','detail(if ({on}) "attachment" else "video"'),
]
