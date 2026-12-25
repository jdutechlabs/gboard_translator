package com.ritmada.keyboard

data class EmojiItem(val emoji: String, val keywords: String)

data class EmojiCategory(val name: String, val emojis: List<EmojiItem>)

object EmojiData {

    val categories: List<EmojiCategory> = listOf(
        EmojiCategory(
            "Smileys",
            items(
                "😀" to "grin smile happy face",
                "😃" to "smile happy face",
                "😄" to "laugh happy face",
                "😁" to "grin beaming face",
                "😆" to "laugh squint face",
                "😅" to "sweat smile face",
                "😂" to "laugh tears joy",
                "🤣" to "rofl rolling laugh",
                "😊" to "blush smile happy",
                "😇" to "angel halo innocent",
                "🙂" to "smile face",
                "🙃" to "upside down smile",
                "😉" to "wink face",
                "😌" to "relieved calm face",
                "😍" to "love heart eyes",
                "🥰" to "love hearts smiling"
            )
        ),
        EmojiCategory(
            "People",
            items(
                "👋" to "wave hello hand",
                "🤚" to "raised hand back",
                "🖐" to "hand fingers",
                "✋" to "raised hand stop",
                "🖖" to "vulcan salute",
                "👌" to "ok hand",
                "✌" to "victory peace",
                "🤞" to "fingers crossed luck",
                "🤟" to "love you gesture",
                "🤘" to "rock horns",
                "🤙" to "call me hand",
                "👈" to "point left",
                "👉" to "point right",
                "👆" to "point up",
                "👇" to "point down",
                "👍" to "thumbs up like"
            )
        ),
        EmojiCategory(
            "Nature",
            items(
                "🐶" to "dog puppy pet",
                "🐱" to "cat kitten pet",
                "🐭" to "mouse rodent",
                "🐹" to "hamster pet",
                "🐰" to "rabbit bunny",
                "🦊" to "fox animal",
                "🐻" to "bear animal",
                "🐼" to "panda animal",
                "🐨" to "koala animal",
                "🐯" to "tiger animal",
                "🦁" to "lion animal",
                "🐮" to "cow animal",
                "🐷" to "pig animal",
                "🐸" to "frog animal",
                "🐵" to "monkey face",
                "🌳" to "tree nature plant"
            )
        ),
        EmojiCategory(
            "Food",
            items(
                "🍏" to "green apple fruit",
                "🍎" to "red apple fruit",
                "🍐" to "pear fruit",
                "🍊" to "orange fruit",
                "🍋" to "lemon fruit",
                "🍌" to "banana fruit",
                "🍉" to "watermelon fruit",
                "🍇" to "grapes fruit",
                "🍓" to "strawberry fruit",
                "🫐" to "blueberries fruit",
                "🍈" to "melon fruit",
                "🍒" to "cherries fruit",
                "🍑" to "peach fruit",
                "🥭" to "mango fruit",
                "🍍" to "pineapple fruit",
                "🥥" to "coconut fruit"
            )
        ),
        EmojiCategory(
            "Travel",
            items(
                "🚗" to "car red travel",
                "🚕" to "taxi car travel",
                "🚙" to "suv car travel",
                "🚌" to "bus travel",
                "🚎" to "trolleybus travel",
                "🏎" to "race car fast",
                "🚓" to "police car",
                "🚑" to "ambulance hospital",
                "🚒" to "fire engine",
                "🚐" to "minibus travel",
                "🚚" to "truck delivery",
                "🚛" to "lorry truck",
                "🚜" to "tractor farm",
                "🛴" to "scooter ride",
                "🚲" to "bicycle bike",
                "🛵" to "motor scooter"
            )
        ),
        EmojiCategory(
            "Symbols",
            items(
                "❤️" to "heart red love",
                "🧡" to "heart orange love",
                "💛" to "heart yellow love",
                "💚" to "heart green love",
                "💙" to "heart blue love",
                "💜" to "heart purple love",
                "🖤" to "heart black love",
                "🤍" to "heart white love",
                "🤎" to "heart brown love",
                "💔" to "broken heart sad",
                "💕" to "two hearts love",
                "💞" to "revolving hearts love",
                "💓" to "beating heart love",
                "💗" to "growing heart love",
                "💖" to "sparkling heart love",
                "💘" to "heart arrow love"
            )
        )
    )

    private val allEmojis: List<EmojiItem> by lazy {
        categories.flatMap { it.emojis }
    }

    fun search(query: String, limit: Int = 24): List<EmojiItem> {
        val tokens = query.trim().lowercase()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return allEmojis.take(limit)
        return allEmojis.asSequence()
            .filter { item ->
                val haystack = (item.keywords + " " + item.emoji).lowercase()
                tokens.all { haystack.contains(it) }
            }
            .take(limit)
            .toList()
    }

    private fun items(vararg pairs: Pair<String, String>): List<EmojiItem> {
        return pairs.map { EmojiItem(it.first, it.second) }
    }
}
