package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.CaseId
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationId
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Canceled
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Paused
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.mother.TestFaker
import mystery.game.backend.shared.mother.UserIdMother
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Never pass a wide range to Faker's `nextLong(LongRange)`: in 2.0.0-rc.13 it iterates every element (`minOrNull`/`maxOrNull`
 * over the range) and hangs, so use `nextLong(from, until)`.
 *
 * Dates are UTC and truncated to milliseconds (MongoDB precision), and a status date is never before `startedAt`.
 * [ClockMother][mystery.game.backend.shared.mother.ClockMother] truncates to micros, so it is not used here.
 */
object InvestigationMother {
    private const val FROM_EPOCH_MILLIS = 1_577_836_800_000L // 2020-01-01T00:00:00Z
    private const val TO_EPOCH_MILLIS = 1_893_456_000_000L // 2030-01-01T00:00:00Z
    private const val MAX_GAP_MILLIS = 7L * 24 * 60 * 60 * 1000

    fun random(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        status: InvestigationStatus = randomStatus(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = Investigation.restore(id, caseId, userId, startedAt, status, progress)

    fun ongoing(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        since: OffsetDateTime = onOrAfter(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = random(id, caseId, userId, startedAt, Ongoing(since), progress)

    fun paused(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        at: OffsetDateTime = onOrAfter(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = random(id, caseId, userId, startedAt, Paused(at), progress)

    fun canceled(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        at: OffsetDateTime = onOrAfter(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = random(id, caseId, userId, startedAt, Canceled(at), progress)

    fun finished(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        userId: UserId = UserIdMother.random(),
        startedAt: OffsetDateTime = randomStartedAt(),
        at: OffsetDateTime = onOrAfter(startedAt),
        progress: Progress = ProgressMother.random(),
    ): Investigation = random(id, caseId, userId, startedAt, Finished(at), progress)

    /** A random UTC date between 2020 and 2030, in whole milliseconds. */
    fun randomStartedAt(): OffsetDateTime =
        utc(TestFaker.faker.random.nextLong(FROM_EPOCH_MILLIS, TO_EPOCH_MILLIS))

    /** A random UTC date equal to or up to a week after [date], in whole milliseconds. */
    fun onOrAfter(date: OffsetDateTime): OffsetDateTime =
        utc(date.toInstant().toEpochMilli() + TestFaker.faker.random.nextLong(0L, MAX_GAP_MILLIS))

    private fun randomStatus(startedAt: OffsetDateTime): InvestigationStatus {
        val date = onOrAfter(startedAt)
        return when (TestFaker.faker.random.nextInt(0..3)) {
            0 -> Ongoing(date)
            1 -> Paused(date)
            2 -> Canceled(date)
            else -> Finished(date)
        }
    }

    private fun utc(epochMillis: Long): OffsetDateTime =
        OffsetDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC)
}
