package com.example.jmd.features.dash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jmd.features.invoice.domain.repository.model.Invoice
import com.example.jmd.features.invoice.domain.repository.usecases.GetInvoicesUseCase
import com.example.jmd.utils.DateFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import java.util.Calendar

private const val RECENT_INVOICE_COUNT = 3

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val getInvoicesUseCase: GetInvoicesUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(
        DashboardState(financialYear = DateFormatter.getCurrentFinancialYear())
    )

    val state = _state.asStateFlow()

    init {
        observeInvoices()
    }

    private fun observeInvoices() {

        getInvoicesUseCase()
            .onStart {
                _state.update { it.copy(isLoading = true) }
            }
            .catch { exception ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = exception.message
                    )
                }
            }
            .onEach { invoices ->
                _state.update { it.withStatsFrom(invoices) }
            }
            .launchIn(viewModelScope)
    }

    private fun DashboardState.withStatsFrom(
        invoices: List<Invoice>
    ): DashboardState {

        val calendar = Calendar.getInstance()
        val month = calendar.get(Calendar.MONTH) + 1
        val year = calendar.get(Calendar.YEAR)

        val thisMonth = invoices.filter { it.isIn(month, year) }

        return copy(
            isLoading = false,
            error = null,
            totalInvoices = invoices.size,
            thisMonthInvoices = thisMonth.size,
            totalValue = invoices.sumOf { it.totalAmount },
            thisMonthValue = thisMonth.sumOf { it.totalAmount },
            // DAO already ORDER BY id DESC deta hai, isliye seedha take()
            recentInvoices = invoices.take(RECENT_INVOICE_COUNT)
        )
    }

    /**
     * Date picker "d/M/yyyy" format me store karta hai (DateField dekho).
     * Purane ya adhoore records par crash na ho isliye parsing defensive hai.
     */
    private fun Invoice.isIn(month: Int, year: Int): Boolean {

        val parts = invoiceDate.split("/")
        if (parts.size != 3) return false

        val invoiceMonth = parts[1].trim().toIntOrNull() ?: return false
        val invoiceYear = parts[2].trim().toIntOrNull() ?: return false

        return invoiceMonth == month && invoiceYear == year
    }
}
