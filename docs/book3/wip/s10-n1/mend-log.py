p="engine/src/main/kotlin/studio/engine/query/CallFold.kt"; s=open(p).read()
def r(a,b):
    global s
    assert s.count(a)==1,a
    s=s.replace(a,b)
r('''    private var letGo = false
''','''    private var letGo = false

    /** Rings in vain that no line has told of yet. Somebody else may have rung since. */
    private val untold = mutableListOf<Int>()
''')
r('''        letGo = asked != null && role != CallRole.Answer
''','''        letGo = asked != null && role != CallRole.Answer
        if (!refused) untold.add(calls.lastIndex)
''')
r('''    ): Int? {
        val index = open ?: return null
        val call = calls[index]
        return index.takeIf {
            if (contact ==
                null
            ) {
                call.contact == null && call.who == who(event)
            } else {
                call.contact == contact
            }
        }
    }
''','''    ): Int? = open?.takeIf { calls[it].isWith(contact, event) }

    private fun CallLog.Entry.isWith(
        contact: ContactId?,
        event: SysEvent,
    ): Boolean = this.contact == contact && (contact != null || who == who(event))
''')
r('''    /** The ring that he has just heard and the line which says that he missed it are one call. Who rings in vain ends no other. */''',
'''    /** A ring that he has heard and the line which says that he missed it are one call. Who rings in vain ends no other. */''')
r('''        val rang = openWith(contact(event), event)?.takeIf { calls[it].way in untaken }
''','''        val with = contact(event)
        val rang =
            (untold + listOfNotNull(open)).lastOrNull { calls[it].way in untaken && calls[it].isWith(with, event) }
''')
r('''            open = null
        }
    }

    /** Somebody speaks''','''            untold.remove(rang)
            if (open == rang) open = null
        }
    }

    /** Somebody speaks''')
open(p,"w").write(s)
