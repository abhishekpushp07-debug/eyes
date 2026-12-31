import json
S='apps/social/src/main/kotlin/studio/apps/social/'
B=[]
def b(slot,rule,want,f,old,new):
    s=open(S+f).read(); n=s.count(old)
    if n!=1: print('COUNT',n,rule,f)
    B.append([S+f,old,new,rule+' > '+want,slot])
# 13
b('FR','13 a line that nobody posted is not promised as a post','aLineThatNobodyPostedIsNoPost','feed/FeedScreen.kt','feed.entries.take(held).count { it is PostFace }','held')
b('FR','13 a clip is a kind of row of its own','wordsAPictureAndAClipAreThreeKindsOfRows','feed/FeedRows.kt','post.said.clip != null -> RowType.CLIP','post.said.clip != null -> RowType.PICTURE')
b('PA','13 what came in while a page was open waits above the feed','whatCameWhileHeHadAPageOpenWaitsAboveTheFeed','feed/Arrivals.kt','rememberSaveable { mutableStateOf(newest) }','remember { mutableStateOf(newest) }')
b('RO','13 a name in the feed leads to that person','theFeedLeadsToAPersonAndTheDiaryToAPost','feed/PostCard.kt','acts.page(post.from.id)','acts.page(post.id)')
b('FA','13 what was taken down does not also say that it was changed','FacesTest','feed/Faces.kt','shown.takeUnless { change.gone }','shown')
# 14
b('ST','14 nobody is promised more hours than there are','StoryStripShotsTest','story/StoryWords.kt','counted((minutes / HOUR).toLong()','counted(((minutes + HOUR - 1) / HOUR).toLong()')
b('ST','14 in the last hour the line is thick again, seen or not','StoryStripShotsTest','story/BurningRing.kt','if (life.seen && !life.kept && !life.last)','if (life.seen && !life.kept)')
b('ST','14 the empty frame says that somebody took it down','theEmptyFrameSaysWhyItIsEmpty','story/StoryWords.kt','if (life.gone) P63Words.STORY_TAKEN else P63Words.STORY_GONE','P63Words.STORY_GONE')
b('PA','14 the strip goes to the card once and then stays where he puts it','heIsLedToThatCardOnlyOnce','Pages.kt','null -> FeedAt(desk, story, way) { story = null }','null -> FeedAt(desk, story, way) { }')
# 15
b('SS','15 a finger turns the stories','aFingerTurnsThePagesToo','story/StoryScreen.kt','HorizontalPager(pager, Modifier.weight(FULL)) { page ->','HorizontalPager(pager, Modifier.weight(FULL), userScrollEnabled = false) { page ->')
b('SS','15 of a story that is over nothing below it can be kept','StoryScreenTest','story/StoryScreen.kt','comments = last.comments.untouched()','comments = last.comments')
b('RO','15 the back of the phone leaves the story and not the app','thePhonesOwnBackLeavesOnePageAndNotTheApp','story/StoryScreen.kt','    PageBackHandler(acts.leave)\n','')
b('PF','15 beside a story of the strip stand those of the strip','besideAStoryStandTheOnesHeCameFrom','PageFaces.kt','if (feed.stories.any { it.id == first }) return feed.stories','')
b('PF','15 where nothing can be kept no word offers it','whatCannotBeKeptOffersNoWordForIt','PageFaces.kt','faces.story(view, can(view.line), feed.minute)','faces.story(view, true, feed.minute)')
b('PA','15 a story that ends while he looks is gone once he leaves','aStoryThatEndsWhileHeLooksIsGoneOnceHeLeaves','Pages.kt','val stories = remember(desk, first) { desk.pages.stories(first) }','val stories = remember(first) { desk.pages.stories(first) }')
# 16
b('PF','16 his page shows the picture that the app has of him','aPageCountsWhatStandsNowAndItsShelfSaysWhatHappenedSince','PageFaces.kt','person.copy(face = account?.picture ?: person.face)','person')
b('PF','16 what was taken down is not counted','aPageCountsWhatStandsNowAndItsShelfSaysWhatHappenedSince','PageFaces.kt','own.count { it.line.body != null }','own.size')
b('PR','16 a single silent day is a gap too','aDiaryNamesItsMonthsAndDaysAndCountsTheDaysBetween','profile/PageRows.kt','if (quiet > NONE) add','if (quiet > NEXT) add')
b('PR','16 what leads nowhere is no button on the shelf','whatStandsNowhereIsReadOutAndIsNoButton','profile/Tiles.kt','if (one.leads) {','if (one.id.isNotEmpty()) {')
b('RO','16 a picture of the diary opens its post','theFeedLeadsToAPersonAndTheDiaryToAPost','Pages.kt','PersonActs({ way.go(desk.pages.open(it)) }','PersonActs({ }')
b('PA','16 his page says what stands there now','aPersonsPageSaysWhatStandsThereNow','Pages.kt','        remember(desk, id) {\n            val who','        remember(id) {\n            val who')
# 17
b('SP','17 the words of a deleted comment are in no node','whatWasTakenDownIsInNoNodeUnlessItIsKept','comments/SmallPrint.kt','if (print.gone == null || print.kept) said else ""','said')
b('SP','17 what he kept folds itself up again','whatHeHasKeptFoldsItselfUp','comments/SmallPrint.kt','    val take = {\n        open = false\n','    val take = {\n')
b('SP','17 nothing of a post is cut off on its page','theWholeOfAPostIsOnItsPage','comments/PostScreen.kt','SaidRow(post.said, style, whole = true)','SaidRow(post.said, style)')
b('PF','17 the words before are there only where the player has them','theWordsBeforeOpenOnlyWhereThePlayerHasThem','PageFaces.kt','lastOrNull { it.line.keep != line.keep }','lastOrNull()')
# 18
b('RL','18 a finger holds the clip and lets it run on','aFingerHoldsItPullsItThroughItsTimeAndLetsItRunOn','reel/ReelStage.kt','Modifier.held(hand, look.playing)','Modifier')
b('RL','18 a pull begins where the clip stood','aFingerHoldsItPullsItThroughItsTimeAndLetsItRunOn','reel/ReelStage.kt','hand.to(from + (way * hand.frames).toInt())','hand.to((way * hand.frames).toInt())')
b('RL','18 one decoder, one clip','thirtySwipesNeverHoldMorePicturesThanThePhoneAllows','reel/ReelDeck.kt','if (video.decoders.value < TWO) null else open(page.inc(), ClipRole.NEXT)','open(page.inc(), ClipRole.NEXT)')
b('RL','18 who comes to a kept picture finds it standing still','aKeptPictureOpensAtItsFrameAndStandsStill','reel/ReelPager.kt','starts && order[pager.settledPage] != first.held','starts')
b('RR','18 what was taken down is not heard any longer','aReelThatIsTakenDownWhileHeWatchesLeavesAPageThatSaysSo','reel/ReelPager.kt','        if (!stands) deck.hold()\n','')
# 20
b('LV','20 the newest line stays in sight in large type','StreamShotsTest','live/StreamPage.kt','scroll.scrollTo(scroll.maxValue)','scroll.scrollTo(0)')
b('LV','20 the room has the name of whoever is live','theRoomRunsInTheMountedAppUntilItsEnd','live/RoomFace.kt','room.name.ifEmpty { title }','title')
b('LV','20 an empty room is there until it is over','anEmptyRoomIsThereUntilItIsOver','live/StreamPage.kt','if (room.said.isEmpty() && room.state is RoomState.Ended) return','if (room.said.isEmpty()) return')
b('LV','20 a room that ends with the evening ends at its last minute','theRoomRunsInTheMountedAppUntilItsEnd','live/RoomFace.kt','room.endedAt ?: now','room.endedAt')
# 21
b('PL','21 the number on the app counts what is new','theNumberCountsWhatIsNewAndNothingThatIsStillToCome','SocialPlugin.kt','override fun badge(state: SessionState) = state.badge(pages)','override fun badge(state: SessionState) = state.badge(pages.take(0))')
b('PL','21 an app of another kind stays dark','anAppOfAnotherTitleOrKindStaysDark','SocialPlugin.kt','if (playing == null || route.app !in apps) return','if (playing == null) return')
b('PL','21 a phone that plays another run gets no page','anAppOfAnotherTitleOrKindStaysDark','SocialPlugin.kt','if (host !is SessionPhoneHost<*, *, *> || !host.attachedTo(playing.session)) return','if (host !is SessionPhoneHost<*, *, *>) return')
b('RO','21 a new link leads on, whatever is open','aLinkLeadsToAPostToACommentUnderItAndToAStory','SocialDesk.kt','key(route.thread, route.at) { Pages(desk) }','Pages(desk)')
b('PF','21 a comment that only he has leads to its page','aCommentUnderAStoryThatOnlyHeStillHasLeadsToIt','PageFaces.kt','?: hosts[thing.line.place]?.let(::place)','')
# 22
b('AX','22 the page of the person is a named action at the post','whatAFingerDoesHasAName','feed/PostCard.kt','Modifier.fillMaxWidth().action(page) { acts.page(post.from.id) }','Modifier.fillMaxWidth()')
b('RO','22 the minute of a post is heard on its page','aPostOpensWithItsCommentsAndBothCanBeKept','comments/PostScreen.kt','val page = remember(post, words) { words.pageOf(post) }','val page = post.from.name')
b('SS','22 without motion a page is turned at once','StoryScreenTest','story/StoryScreen.kt','if (Studio.reduceMotion) null else Studio.motion.appOpen.spec','Studio.motion.appOpen.spec')
b('SS','22 the left arrow goes back','theStoryLooksAtOneAfterTheOther','story/StoryA11y.kt','back -> BACK','back -> ON')
# 38
b('FI','38 a new search begins with nothing','aWordLeadsToACommentAndBackToWhatHeFound','find/FindScreen.kt','        face.value = FindFace()\n        leave()','        leave()')
b('FI','38 the next letter begins at the top','theNextLetterBeginsAtTheTop','find/FindScreen.kt','key(face.typed) {','key(Unit) {')
b('FI','38 every place of a word is marked','everyPlaceOfEveryWordIsMarkedAndTheWritingStays','find/FoundRow.kt',"typed.split(' ').mapNotNull(paper::find)","listOf(typed).mapNotNull(paper::find)")
b('FI','38 no keyboard for who comes back','aWordLeadsToACommentAndBackToWhatHeFound','find/FindScreen.kt','if (input.text.isEmpty()) focus.requestFocus()','focus.requestFocus()')
b('PF','38 a comment says under whose post it stands','whatASearchFoundSaysWhatItIsAndLeadsThere','PageFaces.kt','to = host?.let { faces.person(it.line.from).name }.orEmpty()','to = ""')
# 39
b('RO','39 a comment under a story can be kept','whatStandsUnderAStoryIsReadAndKeptThere','Pages.kt','?: desk.pages.line(id)) }','?: null) }')
b('PF','39 what people wrote stands under the story','PageFacesTest','PageFaces.kt','.copy(comments = comments.toPersistentList())','')
b('SS','39 a story of words gives way to what people wrote','aStoryOfWordsGivesWayToWhatPeopleWroteAndAPictureDoesNot','story/StoryPage.kt','val short = story.comments.isNotEmpty() && story.said?.picture == null','val short = story.comments.isEmpty() && story.said?.picture == null')
b('PF','39 a comment of the next morning names its day under a story too','aStoryNamesTheDayOfWhateverHappenedToIt','PageFaces.kt','val comments = view.comments.map { comment(it, view.line.at) }\n        return faces.story','val comments = view.comments.map { comment(it, it.line.at) }\n        return faces.story')
# 12
b('CO','12 no page has a colour of its own','noPageHasAColourOfItsOwn','feed/FeedScreen.kt','Column(Modifier.fillMaxSize().background(Studio.colors.surface0))','Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White))')
slots={'FR':['FeedScrollTest','FeedRowsTest','FeedShotsTest'],'PA':['PagesTest'],'RO':['SocialRoadsTest'],'FA':['FacesTest'],'ST':['StoryStripTest','StoryStripShotsTest'],'SS':['StoryScreenTest','StoryScreenShotsTest'],'PF':['PageFacesTest'],'PR':['PageRowsTest','ShelfTest','ProfileShotsTest'],'SP':['SmallPrintTest','PostShotsTest'],'RL':['ReelScreenTest','ReelPagerTest','ReelShotsTest'],'RR':['SocialReelRoadTest'],'LV':['StreamPageTest','RoomFaceTest','RoomAtTheEndTest','StreamShotsTest'],'PL':['SocialPluginTest'],'AX':['SocialA11yTest'],'FI':['FindScreenTest','FoundRowTest','SocialFindRoadTest'],'CO':['ColoursTest','SocialWordsTest']}
print(len(B))
json.dump({'task':':apps:social:testDebugUnitTest','slots':slots,'breaks':B},open('docs/book3/wip/s09-r18/b-social.json','w'),ensure_ascii=False,indent=1)
