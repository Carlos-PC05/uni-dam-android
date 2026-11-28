package com.example.aplicacion.ui.inversiones

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.investment.InvestmentRejected
import com.example.aplicacion.data.investment.InvestmentRepository
import com.example.aplicacion.data.investment.PendingInvestmentStore
import com.example.aplicacion.model.Investment
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class InvestmentsUiState(
    val busy: Boolean = false,
    val loaded: Boolean = false,
    val message: String? = null,
    val investments: List<Investment> = emptyList(),
    val detail: Investment? = null,
    val form: InvestmentForm = InvestmentForm(),
    val pending: Investment? = null,
    val confirmedId: String? = null,
)

@HiltViewModel
class InvestmentsViewModel @Inject constructor(
    private val repository: InvestmentRepository,
    private val pendingStore: PendingInvestmentStore,
) : ViewModel() {
    private val _state = MutableStateFlow(InvestmentsUiState())
    val state = _state.asStateFlow()

    fun load(uid: String, id: String? = null) = perform("No se han podido consultar las inversiones. Reintenta.") {
        if (id == null) {
            val investments = repository.list(uid)
            _state.update { it.copy(loaded = true, investments = investments) }
        } else {
            val investment = repository.find(uid, id)
            _state.update { it.copy(loaded = true, detail = investment) }
        }
    }

    fun loadForm(uid: String) {
        if (_state.value.loaded) return
        perform("No se ha podido recuperar el formulario. Reintenta.") {
            val pending = pendingStore.loadInvestment(uid)
            _state.update { it.copy(loaded = true, pending = pending, form = pending?.toForm() ?: it.form) }
        }
    }

    fun edit(form: InvestmentForm) = _state.update {
        if (it.busy || it.pending != null) it else it.copy(form = form, message = null)
    }

    /** Conserva el identificador y los datos enviados hasta obtener confirmación remota. */
    fun save(uid: String) {
        val state = _state.value
        if (!state.loaded || state.busy || state.confirmedId != null) return
        val investment = try {
            state.pending ?: state.form.toInvestment(UUID.randomUUID().toString(), LocalDate.now())
        } catch (error: IllegalArgumentException) {
            _state.update { it.copy(message = error.message) }
            return
        }
        perform("No se ha podido confirmar la inversión. Puedes reintentar el guardado.") {
            pendingStore.saveInvestment(uid, investment)
            _state.update { it.copy(pending = investment) }
            try {
                repository.create(uid, investment)
            } catch (_: InvestmentRejected) {
                pendingStore.clearInvestment(uid)
                _state.update {
                    it.copy(
                        pending = null,
                        message = "Firestore rechazó la inversión. Revisa los datos antes de volver a guardar.",
                    )
                }
                return@perform
            }
            pendingStore.clearInvestment(uid)
            _state.update { it.copy(confirmedId = investment.id) }
        }
    }

    private fun perform(failure: String, action: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                withTimeout(30_000) { action() }
            } catch (_: TimeoutCancellationException) {
                _state.update { it.copy(message = failure) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(message = failure) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
