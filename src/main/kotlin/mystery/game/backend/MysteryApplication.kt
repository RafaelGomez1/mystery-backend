package mystery.game.backend

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class MysteryApplication

fun main(args: Array<String>) {
    runApplication<MysteryApplication>(*args)
}
