package androidx.compose.ui.semantics

private val asResource = SemanticsPropertyKey<Boolean>("TestTagsAsResourceId")

var SemanticsPropertyReceiver.testTagsAsResourceId by asResource
