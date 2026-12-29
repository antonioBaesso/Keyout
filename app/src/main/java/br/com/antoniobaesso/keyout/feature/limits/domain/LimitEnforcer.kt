package br.com.antoniobaesso.keyout.feature.limits.domain

import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceController
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.PolicyLock
import br.com.antoniobaesso.keyout.feature.guardian.domain.AuthResult
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianAuth
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppTime(
    val packageName: String,
    val limit: Limit,
    val usedMs: Long,
    /** Limite de hoje mais [extraMs]. */
    val allowedMs: Long,
    /** Tempo de hoje além do limite: os minutos liberados com a senha e o que já tinha passado do limite. */
    val extraMs: Long,
    val blocked: Boolean,
    /** Hoje é um dia sem limite para este app. */
    val freeToday: Boolean,
)

data class LimitsStatus(
    /** Com [ControlMode.Off], nada é medido nem bloqueado. */
    val mode: ControlMode = ControlMode.Off,
    val hasUsageAccess: Boolean = false,
    val apps: Map<String, AppTime> = emptyMap(),
    /** Só na proteção básica: apps que o Keyout cobre por escolha do responsável, e não pelo tempo. */
    val suspendedByHand: Set<String> = emptySet(),
) {
    val active: Boolean get() = mode != ControlMode.Off
    val blocked: Set<String> get() = apps.values.filter { it.blocked }.map { it.packageName }.toSet()
    val freeToday: Set<String> get() = apps.values.filter { it.freeToday }.map { it.packageName }.toSet()
}

/** Resultado de uma conferência, com o que o serviço precisa fazer em seguida. */
data class Check(
    val status: LimitsStatus,
    /** App que estava em uso e acabou de ser bloqueado. */
    val interrupted: String? = null,
    /** Alguém tocou em um app bloqueado e já fechou o aviso do Android. */
    val blockedAppTapped: Boolean = false,
    /** Só na proteção básica: app bloqueado que está em uso agora e precisa ser coberto. */
    val toCover: String? = null,
    /** Só na proteção básica: app bloqueado que continua visível em janela flutuante, por cima das outras telas. */
    val floating: String? = null,
    val nextInMs: Long,
    /** Falha que não impediu o bloqueio, como não conseguir gravar o uso. Será tentada de novo. */
    val problem: RuntimeException? = null,
)

sealed interface GrantResult {
    data object Granted : GrantResult
    data object WrongPassword : GrantResult
    data class Wait(val remainingMs: Long) : GrantResult

    /** O app não tem mais limite, ou falta o acesso ao uso: mais minutos não o liberariam. */
    data object NotPossible : GrantResult
}

/** Mede o uso do dia e mantém suspensos exatamente os apps com limite que já esgotaram o tempo. */
@Singleton
class LimitEnforcer @Inject constructor(
    private val controller: DeviceController,
    private val lock: PolicyLock,
    private val store: LimitsStore,
    private val usage: UsageSource,
    private val clock: DayClock,
    private val auth: GuardianAuth,
) {
    private val _status = MutableStateFlow(LimitsStatus())
    val status = _status.asStateFlow()

    // Tudo abaixo só é usado com a trava.
    private var tracker: UsageTracker? = null
    private var lastWallMs = 0L
    private var lastElapsedMs = 0L
    private var savedAtMs: Long? = null

    /** Com [saveNow], grava o uso sem esperar o próximo intervalo. */
    suspend fun check(saveNow: Boolean = false): Check = lock.withLock { evaluate(saveNow) }

    /** Espera até [ms], ou menos se um limite mudar ou o controle for removido. */
    suspend fun awaitNext(ms: Long) = lock.awaitChange(ms)

    /**
     * Com null, remove o limite. Se o tempo de hoje mudar, ele passa a ser o total do dia: o tempo extra já
     * liberado é descartado.
     */
    suspend fun setLimit(packageName: String, limit: Limit?) {
        lock.withLock {
            check(controller.mode() != ControlMode.Off) { "A proteção está desligada" }
            val today = clock.dayOf(clock.wallMs())
            val before = store.limits()[packageName]?.minutes?.get(today.weekday)
            val changesToday = limit?.minutes?.get(today.weekday) != before
            store.setLimit(packageName, limit, dropExtraOn = today.name.takeIf { changesToday })
            if (limit == null) controller.setSuspended(setOf(packageName), false)
            evaluate(saveNow = false)
        }
        lock.notifyChange()
    }

    /** Libera [minutes] a partir de agora, só hoje. A senha é conferida aqui, para nenhuma tela pular a regra. */
    suspend fun grant(password: String, packageName: String, minutes: Int): GrantResult {
        require(minutes in Limit.MINUTES) { "Minutos fora do intervalo" }
        when (val result = auth.verify(password)) {
            AuthResult.Ok -> Unit
            AuthResult.Wrong -> return GrantResult.WrongPassword
            is AuthResult.Wait -> return GrantResult.Wait(result.remainingMs)
        }
        val granted = lock.withLock {
            val now = evaluate(saveNow = false).status
            val app = now.apps[packageName]
            if (app == null || !now.hasUsageAccess) return@withLock false
            // O uso pode ter passado do permitido, por exemplo se o limite foi reduzido.
            val overrun = (app.usedMs - app.allowedMs).coerceAtLeast(0)
            store.addExtra(clock.dayOf(clock.wallMs()).name, packageName, overrun + minutes * MINUTE_MS)
            evaluate(saveNow = true)
            controller.suspendedAmong(setOf(packageName)).isEmpty()
        }
        lock.notifyChange()
        return if (granted) GrantResult.Granted else GrantResult.NotPossible
    }

    private suspend fun evaluate(saveNow: Boolean): Check {
        val mode = controller.mode()
        if (mode == ControlMode.Off) {
            tracker = null
            _status.value = LimitsStatus()
            return Check(_status.value, nextInMs = IDLE_MS)
        }
        val notAdopted = attempt { if (mode == ControlMode.DeviceOwner) controller.adoptBasic() }
        // Vale mesmo sem limites: um app suspenso à mão também abriria em outro usuário.
        val escapesOpen = attempt {
            if (mode == ControlMode.DeviceOwner && !controller.areEscapesBlocked()) controller.setEscapesBlocked(true)
        }
        val limits = store.limits()
        val now = clock.wallMs()
        val day = clock.dayOf(now)
        val hasAccess = usage.hasAccess()
        val used = if (hasAccess) measure(now, day) else knownUsage(day)
        val extra = store.extraMs(day.name)
        val suspended = controller.suspendedAmong(limits.keys)
        val times = limits.mapValues { (name, limit) ->
            val usedMs = used[name] ?: 0
            val minutes = limit.minutes[day.weekday]
            val extraMs = extra[name] ?: 0
            val allowedMs = (minutes ?: 0) * MINUTE_MS + extraMs
            // Sem acesso ao uso não há como medir. Liberar premiaria quem desligasse a permissão. Na proteção
            // básica não adianta: sem ele, também não há como saber qual app cobrir.
            val blind = !hasAccess && mode == ControlMode.DeviceOwner
            val free = minutes == null
            AppTime(name, limit, usedMs, allowedMs, extraMs, blocked = !free && (blind || usedMs >= allowedMs), free)
        }
        val exhausted = times.filterValues { it.blocked }.keys
        val toBlock = exhausted - suspended
        val toFree = suspended - exhausted
        val refused = if (toBlock.isEmpty()) emptySet() else controller.setSuspended(toBlock, true)
        if (toFree.isNotEmpty()) controller.setSuspended(toFree, false)

        // Recusado: app desinstalado ou protegido. O limite fica guardado, mas ele não está bloqueado.
        val apps = times.mapValues { (name, app) -> if (name in refused) app.copy(blocked = false) else app }
        val covered = if (mode == ControlMode.Basic) controller.suspendedPackages() else emptySet()
        val status = LimitsStatus(mode, hasAccess, apps, suspendedByHand = covered - times.keys)
        _status.value = status

        // Só depois de bloquear: nada daqui pode deixar um app sem limite.
        val problem = attempt { if (mode == ControlMode.DeviceOwner) applyPolicies(limits.isNotEmpty()) }
            ?: attempt { if (hasAccess) save(day, used, now, saveNow || toBlock.isNotEmpty()) }
            ?: notAdopted
            ?: escapesOpen
        val open = tracker?.open.orEmpty()
        return Check(
            status = status,
            interrupted = (toBlock - refused).firstOrNull { it in open },
            blockedAppTapped = tracker?.takeNotice(now) == true && status.blocked.isNotEmpty(),
            toCover = tracker?.resumed?.firstOrNull { it in covered },
            floating = tracker?.floating(now)?.firstOrNull { it in covered },
            nextInMs = nextInMs(status, untilMidnightMs = day.endMs - now),
            problem = problem,
        )
    }

    private suspend fun attempt(block: suspend () -> Unit): RuntimeException? = try {
        block()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: RuntimeException) {
        e
    }

    private suspend fun applyPolicies(enabled: Boolean) {
        if (controller.hasMonitoringPolicies() != enabled) controller.setMonitoringPolicies(enabled)
    }

    /** Sem acesso, vale o que já foi medido hoje. */
    private suspend fun knownUsage(day: Day): Map<String, Long> {
        tracker = null
        return store.usage(day.name)?.usedMs.orEmpty()
    }

    private suspend fun measure(now: Long, day: Day): Map<String, Long> {
        val elapsed = clock.elapsedMs()
        val current = tracker
        val sinceLast = elapsed - lastElapsedMs
        val clockChanged = current != null && abs((now - lastWallMs) - sinceLast) > CLOCK_TOLERANCE_MS
        val active = when {
            current == null -> resume(day, now)
            clockChanged -> {
                // O instante da última conferência, na hora nova.
                val lastCheck = now - sinceLast.coerceIn(0, MAX_GAP_MS)
                carryOver(current, day, lastCheck, current.usedMs(lastWallMs)).also {
                    it.add(usage.events(lastCheck - OVERLAP_MS, now))
                }
            }
            current.day != day -> {
                // Meia-noite, ou mudança de fuso: separa os dias no ponto exato, com os mesmos apps abertos.
                val from = day.startMs.coerceIn(lastWallMs, maxOf(lastWallMs, now))
                current.add(usage.events(lastWallMs - OVERLAP_MS, from))
                carryOver(current, day, from, current.usedMs(from)).also {
                    it.add(usage.events(from - OVERLAP_MS, now))
                }
            }
            else -> current.also { it.add(usage.events(lastWallMs - OVERLAP_MS, now)) }
        }
        tracker = active
        lastWallMs = now
        lastElapsedMs = elapsed
        return active.usedMs(now)
    }

    /** Continua do ponto gravado, por exemplo depois de reiniciar, ou do início do dia. */
    private suspend fun resume(day: Day, now: Long): UsageTracker {
        val saved = store.usage(day.name)
        val from = (saved?.untilMs ?: day.startMs).coerceIn(day.startMs, maxOf(day.startMs, now))
        return UsageTracker(day, from, saved?.usedMs.orEmpty()).also {
            it.add(usage.events(from - LOOKBACK_MS, now))
            if (tracker == null) it.dropNotice()
        }
    }

    /** Troca de dia ou de hora com o serviço rodando. [before] é o uso já somado no dia de [current]. */
    private suspend fun carryOver(current: UsageTracker, day: Day, from: Long, before: Map<String, Long>): UsageTracker {
        savedAtMs = null // grava já: o ponto salvo está na hora antiga
        val base = if (current.day.name == day.name) {
            before
        } else {
            attempt { store.saveUsage(current.day.name, SavedUsage(before, current.day.endMs)) }
            store.usage(day.name)?.usedMs.orEmpty()
        }
        return current.restart(day, from, base)
    }

    private suspend fun save(day: Day, used: Map<String, Long>, now: Long, force: Boolean) {
        val elapsed = clock.elapsedMs()
        if (!force && savedAtMs?.let { elapsed - it < SAVE_EVERY_MS } == true) return
        store.saveUsage(day.name, SavedUsage(used, now))
        savedAtMs = elapsed
    }

    private fun nextInMs(status: LimitsStatus, untilMidnightMs: Long): Long = when {
        status.suspendedByHand.isNotEmpty() -> BLOCKED_MS
        // À meia-noite um limite pode voltar a valer.
        status.apps.values.all { it.freeToday } -> untilMidnightMs.coerceIn(MIN_MS, IDLE_MS)
        status.blocked.isNotEmpty() -> BLOCKED_MS
        else -> status.apps.values.filterNot { it.freeToday }.map { it.allowedMs - it.usedMs }.filter { it > 0 }.minOrNull()
            ?.coerceIn(MIN_MS, WATCH_MS) ?: WATCH_MS
    }

    companion object {
        private const val MINUTE_MS = 60_000L
        private const val IDLE_MS = 60_000L
        private const val WATCH_MS = 5_000L

        /** Com app bloqueado, confere mais vezes para a tela de senha aparecer logo depois do toque. */
        private const val BLOCKED_MS = 700L
        private const val MIN_MS = 200L
        private const val SAVE_EVERY_MS = 15_000L
        private const val MAX_GAP_MS = 10_000L
        private const val OVERLAP_MS = 5_000L
        private const val CLOCK_TOLERANCE_MS = 2_000L

        /** Quanto olhar para trás para achar um app aberto antes da meia-noite e ainda em uso. */
        private const val LOOKBACK_MS = 6 * 60 * 60_000L
    }
}
