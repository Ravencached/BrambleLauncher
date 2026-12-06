package org.bramble.launcher.catalog

data class AppPresentation(val label: String, val category: String, val description: String, val color: String)

/** Display metadata only: never installs, approves, or advertises an uninstalled application. */
object AppPresentations {
    private val known = mapOf(
        "com.budgestudios.googleplay.HotWheelsUnlimited" to AppPresentation("Hot Wheels Unlimited", "Race", "Build a track. Find an adventure.", "#FFD0BC"),
        "org.khankids.android" to AppPresentation("Khan Academy Kids", "Learn", "A little curiosity goes a long way.", "#BDE7E8"),
        "tv.alphablocks.alphablocksworld" to AppPresentation("Alphablocks World", "Read", "Make friends with letters and sounds.", "#FFE1A6"),
        "com.budgestudios.googleplay.BlueyBLU" to AppPresentation("Bluey: Let's Play!", "Play", "A world of make-believe with Bluey.", "#C6DFF5")
    )
    fun forPackage(packageName: String) = known[packageName]
}
