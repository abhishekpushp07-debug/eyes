package studio.ui.phone.shell

import androidx.compose.runtime.saveable.Saver

/**
 * Keeps a thing as a list. Android gives what the app has saved to a newer app too, and there the list may be shorter or hold
 * something else by now. [read] takes whatever lies in it. Null is its word for "this makes no sense any more": then the thing
 * begins anew, or he would come back into the same crash at every start (law 8). An empty list is nothing to keep.
 */
public fun <T : Any> writtenList(
    write: (T) -> List<*>,
    read: (List<*>) -> T?,
): Saver<T, *> =
    Saver<T, Any>(
        { thing -> write(thing).takeIf { it.isNotEmpty() }?.let { ArrayList(it) } },
        { kept -> (kept as? List<*>)?.let(read) },
    )
