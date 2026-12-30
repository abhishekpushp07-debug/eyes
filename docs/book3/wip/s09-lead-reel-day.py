# base 4f9f63dd1 (book3/s09) - P63.18: a reel names its day in the bar too. Run in the root of the tree. Never compiled. Then add to MorningAfterTest: touch(VISIT), look("reel", "last night, 23:00"), touch("Back")
def sub(f,*prs):
    s=open(f).read()
    for a,c in prs:
        assert s.count(a)==1,(f,a,s.count(a)); s=s.replace(a,c)
    open(f,'w').write(s)
b='apps/social/src/main/kotlin/studio/apps/social/'
sub(b+'reel/ReelPager.kt',('''    val kept: PersistentSet<Int> = persistentSetOf(),
)
''','''    val kept: PersistentSet<Int> = persistentSetOf(),
    val moment: String = post.stamp.minute,
)
'''),
('''    val post = (reels.at(order, pager.currentPage) ?: opened[pager.currentPage]).post
''','''    val shown = reels.at(order, pager.currentPage) ?: opened[pager.currentPage]
'''),
('SignedLine(Signed(post.from, post.stamp.minute))','SignedLine(Signed(shown.post.from, shown.moment))'))
sub(b+'Pages.kt',('return ReelFace(faces.post(view, feed.minute?.date), film, room, kept)','return ReelFace(faces.post(view, feed.minute?.date), film, room, kept, faces.moment(view.line.at, feed.minute))'))
sub(b+'feed/Faces.kt',('lexicon.moment(line.at, now)','moment(line.at, now)'),('lexicon.moment(story.endsAt, now)','moment(story.endsAt, now)'),
('''    /** Whoever came under a thing.''','''    fun moment(
        at: StoryInstant?,
        now: StoryInstant?,
    ): String = lexicon.moment(at, now)

    /** Whoever came under a thing.'''))
