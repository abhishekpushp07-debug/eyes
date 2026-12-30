MODULE = ':sim'
P = 'studio.sim.'
TESTS = [P + 'FieldFixtureTest', P + 'FieldMovesTest', P + 'SeasonFixtureTest', P + 'SeasonCampaignTest']
A, B = 'titles/_fixtures/p65/seasons/s1/', 'titles/_fixtures/p75/'
BREAKS = [
    ('CLEAN', A + 'e1.bind.toml', 'from = 900\n', 'from = 900\n'),
    ('65.15_window', A + 'e1.bind.toml', 'from = 900\n', 'from = 901\n'),
    ('65.15_flags', A + 'e1.story', '{TAILED}', '{SEEN}'),
    ('65.15_sameLine', A + 'e1.story', '"The printing shed. He looked back all the way, so be quick now."', '"The printing shed. And he never turned round."'),
    ('65.15_cueLies', A + 'e1.bind.toml', 'cue = "The lane is empty and quiet.', 'cue = "The lane is full of people.'),
    ('65.15_minuteLate', A + 'e1.bind.toml', 'minute = 2\n', 'minute = 3\n'),
    ('65.15_noDeadline', A + 'e1.bind.toml', 'deadline = 240\n', ''),
    ('75.01_bothClappers', B + 'seasons/s1/e1.story', '"The tide comes up those steps, you know."', '"The tide comes up those steps, you know." {CLAPPER}'),
    ('75.01_otherId', B + 'book/endings.toml', 'id = "hammer"', 'id = "hamer"'),
    ('75.01_otherOption', B + 'book/endings.toml', 'when = ["HUNG-CLAPPER"]', 'when = ["HUNG"]'),
    ('75.01_noVoice', B + 'seasons/s1/e1.story', '16:35 Quill: [voice note, 0.14]\n', ''),
    ('75.01_silentEpilogue', B + 'seasons/s1/e3.story', '@ Moss\n08:02 Moss: They have found the small boat in the next bay. The oars were lying in it, side by side.\n', ''),
    ('75.01_endlessRoad', B + 'seasons/s1/e2.story', '% IF -HUNG | It stays quiet', '% IF -HUNG+CLAPPER | It stays quiet'),
]
