package com.arkhins.nihonjo.core.listening

import kotlinx.serialization.Serializable

// The pictures of the 聴解 picture questions (課題理解 with four pictures, 発話表現 with a scene and
// an arrow). They are not image files: each is a short list of parts the app draws itself, so a
// clock, a price or a count can never disagree with what is said.

/**
 * One picture: its [parts], drawn in order (the first at the back), the person the [arrow] points
 * at (an index in [parts]; only for a scene) and one plain English [caption] under it.
 */
@Serializable
data class ListeningPicture(
    val parts: List<PicturePart> = emptyList(),
    val arrow: Int? = null,
    val caption: String = ""
) {
    /** A short description for screen readers: the caption, then the labelled parts. */
    val description: String
        get() = buildList {
            if (caption.isNotBlank()) add(caption)
            parts.forEachIndexed { index, part ->
                val name = part.en.ifBlank { part.kind.replace('-', ' ') }
                add(if (index == arrow) "$name, with the arrow" else name)
            }
        }.joinToString(". ")

    /** What is wrong with the picture, if anything; empty when it can be drawn. */
    fun problems(): List<String> = buildList {
        if (parts.isEmpty()) add("no parts")
        parts.forEachIndexed { index, part ->
            if (part.kind !in PictureKinds.all) add("part $index: unknown kind ${part.kind}")
            if (part.color !in PictureKinds.colors) add("part $index: unknown colour ${part.color}")
            if (part.x !in 0f..1f || part.y !in 0f..1f) add("part $index: outside the picture")
            if (part.size !in 0.2f..2.5f) add("part $index: size ${part.size}")
            if (part.count !in 1..PictureKinds.MaxCount) add("part $index: count ${part.count}")
            if (part.kind in PictureKinds.needsValue && part.value.isBlank()) add("part $index: ${part.kind} needs a value")
            if (part.kind == "clock" && part.value.isNotBlank() && clockTime(part.value) == null) {
                add("part $index: clock ${part.value} is not H:MM")
            }
        }
        if (arrow != null) {
            val target = parts.getOrNull(arrow)
            if (target == null) add("arrow at $arrow, but there are ${parts.size} parts")
            else if (target.kind !in PictureKinds.people) add("the arrow points at a ${target.kind}, not a person")
        }
    }
}

/**
 * One part of a picture. [x] is its centre and [y] its bottom, as fractions of the picture's width
 * and height; [size] 1 is the usual size. A person stands on [y]; a thing sits on it. [label] is
 * Japanese from the item itself (furigana markup allowed) with its English in [en]. [value] is what
 * a clock, calendar, price tag, sign or door sign shows: "7:30", "15", "300円", "3番線". [count]
 * draws that many side by side. [color] picks one of the app's colours; empty for the usual one.
 */
@Serializable
data class PicturePart(
    val kind: String,
    val x: Float = 0.5f,
    val y: Float = 0.8f,
    val size: Float = 1f,
    val label: String = "",
    val en: String = "",
    val value: String = "",
    val count: Int = 1,
    val color: String = "",
    /** A person faces left instead of right. */
    val flip: Boolean = false
)

/** The parts the app can draw. */
object PictureKinds {
    const val MaxCount = 8

    val people = setOf("man", "woman", "boy", "girl", "clerk", "doctor")

    /** Buildings and places, drawn with [PicturePart.value] on their sign. */
    val places = setOf("building", "shop", "house", "station")

    val things = setOf(
        // Food and drink
        "apple", "bread", "cake", "egg", "milk", "bento", "bottle", "glass", "teacup", "plate",
        // Things to carry and wear
        "bag", "suitcase", "umbrella", "hat", "shoes", "shirt", "sweater", "coat", "key", "money", "phone",
        // School and office
        "book", "notebook", "pen", "papers", "letter", "computer", "projector", "seal", "box",
        // Rooms and furniture
        "desk", "chair", "table", "bed", "door", "window", "shelf", "counter", "tv", "aircon", "sink", "bath",
        // Getting about
        "bus", "taxi", "train",
        // Health
        "medicine",
        // Drawn from a value
        "clock", "price", "sign"
    )

    val all = people + places + things

    /** Parts that show nothing without a value. */
    val needsValue = setOf("clock", "price", "sign")

    /** The colours a part may ask for: the app's study colours and a few plain ones. */
    val colors = setOf("", "red", "blue", "green", "amber", "violet", "teal", "white", "black", "brown")
}

/** "7:30" as hours and minutes; null when it isn't a time. */
fun clockTime(value: String): Pair<Int, Int>? {
    val (hours, minutes) = value.split(":").takeIf { it.size == 2 } ?: return null
    val h = hours.trim().toIntOrNull()?.takeIf { it in 0..24 } ?: return null
    val m = minutes.trim().toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    return h to m
}

/** Whether the item is asked with pictures: four picture choices, or a scene with an arrow. */
val ListeningItem.hasPictures: Boolean get() = scene != null || asks.any { it.pictures.isNotEmpty() }

/** The key the Listening page counts picture items under, beside the question types. */
const val PictureItemsKey = "picture"
