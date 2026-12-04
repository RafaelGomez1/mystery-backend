package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.investigation.investigation.domain.DisplayCode
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Canceled
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Solved
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.mother.TestFaker
import mystery.game.backend.shared.mother.UserIdMother
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

// Never pass a wide range to Faker's `nextLong(LongRange)`: in 2.0.0-rc.13 it iterates every element
// (`minOrNull`/`maxOrNull` over the range) and hangs, so use `nextLong(from, until)`.
// Dates are truncated to milliseconds (MongoDB precision); ClockMother truncates to micros, so it is not used here.
object InvestigationMother {
    private const val FROM_EPOCH_MILLIS = 1_577_836_800_000L
    private const val TO_EPOCH_MILLIS = 1_893_456_000_000L
    private const val MAX_GAP_MILLIS = 7L * 24 * 60 * 60 * 1000

    fun random(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        displayCode: DisplayCode = DisplayCodeMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        status: InvestigationStatus = randomStatus(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = Investigation.restore(id, caseId, userId, displayCode, startedAt, status, progress)

    fun ongoing(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        displayCode: DisplayCode = DisplayCodeMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        since: OffsetDateTime = onOrAfter(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = random(id, caseId, userId, displayCode, startedAt, Ongoing(since), progress)

    fun canceled(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        displayCode: DisplayCode = DisplayCodeMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        at: OffsetDateTime = onOrAfter(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = random(id, caseId, userId, displayCode, startedAt, Canceled(at), progress)

    fun finished(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        displayCode: DisplayCode = DisplayCodeMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        at: OffsetDateTime = onOrAfter(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = random(id, caseId, userId, displayCode, startedAt, Finished(at), progress)

    fun solved(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        displayCode: DisplayCode = DisplayCodeMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        at: OffsetDateTime = onOrAfter(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = random(id, caseId, userId, displayCode, startedAt, Solved(at), progress)

    fun randomStartedAt(): OffsetDateTime =
        utc(TestFaker.faker.random.nextLong(FROM_EPOCH_MILLIS, TO_EPOCH_MILLIS))

    fun onOrAfter(date: OffsetDateTime): OffsetDateTime =
        utc(date.toInstant().toEpochMilli() + TestFaker.faker.random.nextLong(0L, MAX_GAP_MILLIS))

    private fun randomStatus(startedAt: OffsetDateTime): InvestigationStatus {
        val date = onOrAfter(startedAt)
        return when (TestFaker.faker.random.nextInt(0..3)) {
            0 -> Ongoing(date)
            1 -> Canceled(date)
            2 -> Solved(date)
            else -> Finished(date)
        }
    }

    private fun utc(epochMillis: Long): OffsetDateTime =
        OffsetDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC)
}
