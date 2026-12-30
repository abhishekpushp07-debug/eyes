MODULE = ':ui:testkit'
TESTS = ['studio.ui.testkit.audit.ReadAloudTest']
R = 'ui/testkit/src/main/kotlin/studio/ui/testkit/audit/ReadAloud.kt'
BREAKS = [('85-empty-answer', R, 'root.accessibilityNodeProvider?.createAccessibilityNodeInfo(it.id)?.className != null', 'root.accessibilityNodeProvider?.createAccessibilityNodeInfo(it.id) != null')]
