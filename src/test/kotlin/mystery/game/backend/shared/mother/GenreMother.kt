package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.Genre

object GenreMother {
    fun random(): Genre = Genre.entries[TestFaker.faker.random.nextInt(Genre.entries.size)]

    fun of(raw: String): Genre = Genre.createOrElse(raw) { error("Invalid test genre: $raw") }
}
