MODULE = ':ui:settings'
TESTS = ['studio.ui.settings.SettingsRowTest']
S = 'ui/settings/src/main/kotlin/studio/ui/settings/SettingsScreen.kt'
BREAKS = [
    ('02_onlyOneRow', S, 'LocalSettingsRows.current', 'LocalSettingsRows.current.take(1)'),
    ('02_deadRow', S, 'row.onTap', '({})'),
]
