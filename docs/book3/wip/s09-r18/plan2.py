import json,re
src=open('docs/book3/wip/s09-r18/plan.py').read()
head=src.split('# 13\n')[0]; slots=re.search(r'^slots=.*$',src,re.M).group(0)
exec(head); exec(slots)
b('PF','17 the words before are there only where the player has them','theWordsBeforeOpenOnlyWhereThePlayerHasThem','PageFaces.kt','lastOrNull { it.line.keep != line.keep }','lastOrNull()')
b('LV','20 the newest of the picture stays in sight in large type','theNewestThatThePictureShowedStaysInSight','live/StreamPage.kt','scroll.scrollTo(scroll.maxValue)','scroll.scrollTo(0)')
b('LV','20 a room that ends with the evening ends at its last minute','oneThatEndsWithTheEveningEndsAtItsLastMinute','live/RoomFace.kt','room.endedAt ?: now','room.endedAt')
b('PL','21 a phone that plays another run gets no page','thePhoneOfAnotherRunShowsNothing','SocialPlugin.kt','if (host !is SessionPhoneHost<*, *, *> || !host.attachedTo(playing.session)) return','if (host !is SessionPhoneHost<*, *, *>) return')
b('PF','21 a comment that only he has leads to its page','aCommentUnderAStoryThatOnlyHeStillHasLeadsToIt','PageFaces.kt','?: hosts[thing.line.place]?.let(::place)','')
b('AX','22 the page of the person is a named action at the post','whatAFingerDoesHasAName','feed/PostCard.kt','Modifier.fillMaxWidth().action(page) { acts.page(post.from.id) }','Modifier.fillMaxWidth()')
b('SS','22 without motion a page is turned at once','withoutMotionThePageIsTurnedAtOnce','story/StoryScreen.kt','if (Studio.reduceMotion) null else Studio.motion.appOpen.spec','Studio.motion.appOpen.spec')
b('RO','39 a comment under a story can be kept','whatStandsUnderAStoryIsReadAndKeptThere','Pages.kt','?: desk.pages.line(id)) }','?: desk.pages.line("")) }')
used={x[4] for x in B}
json.dump({'task':':apps:social:testDebugUnitTest','slots':{k:v for k,v in slots.items() if k in used},'breaks':B},open('docs/book3/wip/s09-r18/b-more.json','w'),ensure_ascii=False,indent=1)
