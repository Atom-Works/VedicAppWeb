package com.telugupanchangam.web.admin

import org.springframework.stereotype.Service

/** The 8 Vastu directions (Ashtadikpalaka). Mirrors the app's `feature.services.vastu.Direction`. */
enum class VDirection(val label: String) {
    N("North"), NE("North-east"), E("East"), SE("South-east"),
    S("South"), SW("South-west"), W("West"), NW("North-west")
}

data class VastuZone(val direction: VDirection, val title: String, val text: String, val favorable: Boolean)

/** One room/feature's placement guidance, ported from the app's `rules.DefaultRuleSet`. */
data class VastuRoomRule(
    val roomLabel: String, val favorable: Set<VDirection>, val unfavorable: Set<VDirection>,
    val explanation: String, val recommendation: String
) {
    // Joined once here, in Kotlin, rather than in the template — Thymeleaf has no built-in Set joiner.
    val favorableLabel: String get() = favorable.joinToString(", ") { it.label }
    val unfavorableLabel: String get() = if (unfavorable.isEmpty()) "—" else unfavorable.joinToString(", ") { it.label }
}

/**
 * The Vastu zone guidance and the default room-placement rule set the app ships with — a read-only
 * reference here, since there is no per-user property/floor-plan to assess on this dashboard.
 * Same content, same wording, same "common convention, not one shastra text" caveat as the app.
 */
@Service
class VastuReferenceService {
    val zones: List<VastuZone> = listOf(
        VastuZone(VDirection.N, "North · Kubera's side",
            "Kubera, the god of wealth, rules here. Best for: cash box, locker, main door, windows. Avoid: heavy storage or a blocked wall. Colours: green, light blue.", true),
        VastuZone(VDirection.NE, "North-east · the holiest corner",
            "Ishana (Shiva) rules here, with water at its purest. Best for: pooja room, open yard, water source. Avoid: toilet, kitchen, staircase, heavy storage, septic tank. Colours: white, pale yellow.", true),
        VastuZone(VDirection.E, "East · where the sun rises",
            "Indra rules here. It brings health and fresh energy. Best for: main door, windows, living room. Avoid: a tall wall or heavy things that block the morning sun. Colours: white, light green.", true),
        VastuZone(VDirection.SE, "South-east · Agni's corner",
            "Agni, the fire god, rules here. Best for: kitchen, stove, generator, electric meter. Avoid: bedrooms for couples who argue often, and a water tank here. Colours: orange, red, pink.", true),
        VastuZone(VDirection.S, "South · Yama's side",
            "Yama rules here. This side can carry heavy building. Best for: store room, tall walls, heavy furniture. Avoid: the main door and big openings; a small side door is fine. Colours: red, brown.", false),
        VastuZone(VDirection.SW, "South-west · the heaviest corner",
            "Nirriti rules here. It is the most steady corner. Best for: master bedroom, heavy cupboards, owner's seat. Avoid: borewell, overhead tank, basement, big open windows, toilet. Colours: brown, yellow, cream.", false),
        VastuZone(VDirection.W, "West · Varuna's side",
            "Varuna rules here. A balanced and easy side. Best for: dining room, children's or study room, staircase. Avoid: keeping it dark and damp. Colours: blue, white.", false),
        VastuZone(VDirection.NW, "North-west · Vayu's corner",
            "Vayu, the wind god, rules here. It is the corner of movement. Best for: guest room, garage, store for grains, daughter's room. Avoid: a long stay for the head of the house. Colours: grey, white, cream.", false)
    )

    private fun d(vararg dirs: VDirection) = dirs.toSet()

    val roomRules: List<VastuRoomRule> = listOf(
        VastuRoomRule("Main entrance", d(VDirection.N, VDirection.NE, VDirection.E), d(VDirection.SW),
            "The main entrance is considered strongest in the north, north-east or east, and weakest in the south-west.",
            "If it falls in the south-west, consider an alternate entry or a corrective threshold design."),
        VastuRoomRule("Kitchen", d(VDirection.SE, VDirection.NW), d(VDirection.NE),
            "The kitchen (fire element) is favored in the south-east, with north-west as an accepted alternative; the north-east is avoided.",
            "In the north-east, at minimum keep the stove itself off that corner."),
        VastuRoomRule("Pooja room", d(VDirection.NE, VDirection.N, VDirection.E), d(VDirection.SW, VDirection.S),
            "The pooja room is considered best in the north-east.",
            "If it falls in the south or south-west, keep it as a simple, uncluttered altar rather than a full room."),
        VastuRoomRule("Master bedroom", d(VDirection.SW, VDirection.S, VDirection.W), d(VDirection.NE),
            "The master bedroom is favored in the south-west, giving the head of household stability and grounding.",
            "Avoid the north-east for the master bedroom where possible; it's considered better suited to the pooja room."),
        VastuRoomRule("Bathroom / toilet", d(VDirection.W, VDirection.NW), d(VDirection.NE),
            "Toilets are discouraged in the north-east, which is treated as the most sensitive zone of the plot.",
            "If already built in the north-east, keep the door closed and the exhaust working, and consider relocating if renovating."),
        VastuRoomRule("Borewell / underground water", d(VDirection.NE, VDirection.N, VDirection.E), d(VDirection.SW, VDirection.S),
            "Underground water sources are favored in the north-east (the water element's own zone).",
            "A borewell in the south-west is generally considered the placement to avoid most."),
        VastuRoomRule("Septic tank", d(VDirection.NW, VDirection.W), d(VDirection.NE),
            "The septic tank is favored at the north-west edge, away from the north-east and the plot's centre.",
            "Keep it off the centre line of the plot regardless of which edge it's on."),
        VastuRoomRule("Staircase", d(VDirection.S, VDirection.SW, VDirection.W), d(VDirection.NE),
            "Staircases are favored in the south, south-west or west, rising clockwise when viewed from below.",
            "A north-east staircase is considered a minor rather than critical issue; cosmetic fixes (lighting, keeping it open) help."),
        VastuRoomRule("Overhead water tank", d(VDirection.SW, VDirection.S, VDirection.W), d(VDirection.NE),
            "An overhead tank is favored over the south-west, the zone considered able to bear the most weight.",
            "Avoid placing it directly over the north-east corner."),
        VastuRoomRule("Garden / open space", d(VDirection.NE, VDirection.N, VDirection.E), emptySet(),
            "Open, lighter construction (garden, open yard) is favored in the north and east, keeping that side less built-up.",
            "No specific finding for other directions — this one is advisory only."),
        VastuRoomRule("Living / drawing room", d(VDirection.N, VDirection.E, VDirection.NW), d(VDirection.SW),
            "The living room, where guests are received, is favored in the north, east or north-west — the lighter, more open half of the plot.",
            "The south-west is better reserved for the master bedroom; if the living room must go there, keep furniture heavier and placed toward that corner."),
        VastuRoomRule("Dining room", d(VDirection.W, VDirection.S), d(VDirection.NE),
            "The dining room is favored in the west or south, generally placed next to the kitchen so food travels a short distance.",
            "Avoid the north-east; if unavoidable, keep the dining table away from that exact corner."),
        VastuRoomRule("Children's bedroom", d(VDirection.W, VDirection.NW, VDirection.E), d(VDirection.SW),
            "A children's or students' bedroom is favored in the west, north-west or east.",
            "The south-west is traditionally reserved for the head of household's bedroom, not the children's."),
        VastuRoomRule("Study room", d(VDirection.W, VDirection.N, VDirection.E), d(VDirection.SW),
            "A study room is favored in the west, north or east; sitting to face east or north while studying/working is the usual accompanying guidance.",
            "Avoid the south-west for a dedicated study; a shared-use desk in a living area is a reasonable compromise."),
        VastuRoomRule("Vehicle parking / garage", d(VDirection.NW, VDirection.N, VDirection.W), d(VDirection.NE),
            "Vehicle parking is favored in the north-west, with north or west as accepted alternatives.",
            "Keep heavy vehicles off the north-east corner; it's treated as too sensitive for parked metal mass."),
        VastuRoomRule("Brahmasthan (the plot's centre)", VDirection.entries.toSet(), emptySet(),
            "The Brahmasthan is the open centre of the plot, not a compass direction — it has no favorable or unfavorable facing of its own. " +
                "Tradition calls for it to stay open, light and free of heavy pillars, beams, toilets, the kitchen or a staircase cutting through it.",
            "If this space already has a heavy column, toilet or kitchen over it, treat lightening or relocating it as a higher priority than any single-direction fix."),
        VastuRoomRule("Safe / locker", d(VDirection.N, VDirection.E), d(VDirection.SE, VDirection.S),
            "Money and jewels are kept in the north, Kubera's side. The south-east and south are not liked.",
            "Place it so that its door opens to the north."),
        VastuRoomRule("Store room", d(VDirection.SW, VDirection.S, VDirection.W, VDirection.NW), d(VDirection.NE),
            "Heavy stock and old things go in the south-west, south or west. The north-east should stay light.",
            "Move heavy boxes out of the north-east corner."),
        VastuRoomRule("Guest room", d(VDirection.NW, VDirection.W), d(VDirection.NE),
            "The north-west suits guests, as it is the corner of coming and going.",
            "If it is in the north-east, do not make it a long-stay room."),
        VastuRoomRule("Cash counter / owner's seat", d(VDirection.N, VDirection.E, VDirection.NE), d(VDirection.S, VDirection.SW),
            "Sit facing north or east while handling money, so the cash box opens to the north.",
            "Turn the counter so you face north or east."),
        VastuRoomRule("Machinery / equipment", d(VDirection.SW, VDirection.S, VDirection.W), d(VDirection.NE),
            "Heavy machines sit best in the south, west or south-west. Keep the north-east free.",
            "Shift heavy equipment away from the north-east.")
    )
}
