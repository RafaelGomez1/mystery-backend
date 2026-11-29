package mystery.game.backend

import org.springframework.boot.fromApplication
import org.springframework.boot.with


fun main(args: Array<String>) {
    fromApplication<MysteryApplication>().with(TestcontainersConfiguration::class).run(*args)
}
