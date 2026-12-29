package studio.apps.chat.live

import studio.engine.world.Item
import studio.kernel.StoryInstant

internal val Item.Bubble.messageTime: StoryInstant? get() = at?.takeUnless { dated }
