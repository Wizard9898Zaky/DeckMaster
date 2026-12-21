package com.deckmaster.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deckmaster.engine.SpreadEngine
import com.deckmaster.engine.SpreadEngine.SpreadResult
import com.deckmaster.engine.SpreadEngine.SpreadType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class DeckViewModel(application: Application) : AndroidViewModel(application) {

    // Persisted inputs (birth date / sunrise / target date) survive process death.
    private val prefs = application.getSharedPreferences("deckmaster", Context.MODE_PRIVATE)

    // ──────────────────────────────────────────────────────────────────────────
    // Pre-computed tablets (expensive — compute once on background thread)
    // ──────────────────────────────────────────────────────────────────────────
    private var tablets: Array<List<String>>? = null

    private val _tabletsReady = MutableStateFlow(false)
    val tabletsReady: StateFlow<Boolean> = _tabletsReady.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // User inputs
    // ──────────────────────────────────────────────────────────────────────────
    data class BirthData(
        val year: Int, val month: Int, val day: Int,
        val bornBeforeSunrise: Boolean = false
    )

    private val _birthData = MutableStateFlow<BirthData?>(null)
    val birthData: StateFlow<BirthData?> = _birthData.asStateFlow()

    private val _targetDate = MutableStateFlow<LocalDate>(LocalDate.now())
    val targetDate: StateFlow<LocalDate> = _targetDate.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // Computed results
    // ──────────────────────────────────────────────────────────────────────────
    private val _spreads = MutableStateFlow<List<SpreadResult>>(emptyList())
    val spreads: StateFlow<List<SpreadResult>> = _spreads.asStateFlow()

    private val _birthCard = MutableStateFlow<String>("")
    val birthCard: StateFlow<String> = _birthCard.asStateFlow()

    private val _isCalculating = MutableStateFlow(false)
    val isCalculating: StateFlow<Boolean> = _isCalculating.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // UI state
    // ──────────────────────────────────────────────────────────────────────────
    private val _selectedSpreadIndex = MutableStateFlow(0)
    val selectedSpreadIndex: StateFlow<Int> = _selectedSpreadIndex.asStateFlow()

    private val _selectedCardIndex = MutableStateFlow<Int?>(null)
    val selectedCardIndex: StateFlow<Int?> = _selectedCardIndex.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // Actions
    // ──────────────────────────────────────────────────────────────────────────

    fun setBirthData(year: Int, month: Int, day: Int, bornBeforeSunrise: Boolean) {
        var m = month; var d = day; var y = year
        if (bornBeforeSunrise) {
            val (ay, am, ad) = SpreadEngine.adjustForSunrise(y, m, d)
            y = ay; m = am; d = ad
        }
        _birthData.value = BirthData(y, m, d, bornBeforeSunrise)
        // Store the sunrise-adjusted date so restore does not adjust twice.
        prefs.edit()
            .putInt(KEY_BIRTH_YEAR, y)
            .putInt(KEY_BIRTH_MONTH, m)
            .putInt(KEY_BIRTH_DAY, d)
            .putBoolean(KEY_BEFORE_SUNRISE, bornBeforeSunrise)
            .apply()
        recalculate()
    }

    fun clearBirthData() {
        prefs.edit()
            .remove(KEY_BIRTH_YEAR)
            .remove(KEY_BIRTH_MONTH)
            .remove(KEY_BIRTH_DAY)
            .remove(KEY_BEFORE_SUNRISE)
            .apply()
        _birthData.value = null
        _spreads.value = emptyList()
        _birthCard.value = ""
        _selectedCardIndex.value = null
    }

    fun setTargetDate(date: LocalDate) {
        _targetDate.value = date
        prefs.edit().putLong(KEY_TARGET_EPOCH_DAY, date.toEpochDay()).apply()
        recalculate()
    }

    fun selectSpread(index: Int) {
        _selectedSpreadIndex.value = index
        _selectedCardIndex.value = null
    }

    fun selectCard(index: Int) {
        _selectedCardIndex.value = if (_selectedCardIndex.value == index) null else index
    }

    fun clearError() { _error.value = null }

    private fun recalculate() {
        val bd = _birthData.value ?: return
        val td = _targetDate.value
        val t = tablets ?: return

        viewModelScope.launch(Dispatchers.Default) {
            _isCalculating.value = true
            _error.value = null
            try {
                val results = SpreadEngine.getSpreads(
                    bd.year, bd.month, bd.day,
                    td.year, td.monthValue, td.dayOfMonth,
                    t
                )
                withContext(Dispatchers.Main) {
                    // Effective birth card (Joker-substituted when applicable)
                    _birthCard.value = results.firstOrNull()?.birthCard ?: ""
                    // Day-only dates: land on the Day tab, not an unavailable one.
                    val selected = results.getOrNull(_selectedSpreadIndex.value)
                    if (selected != null && !selected.available) {
                        _selectedSpreadIndex.value =
                            results.indexOfFirst { it.available }.coerceAtLeast(0)
                    }
                    _spreads.value = results
                    _selectedCardIndex.value = null
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _error.value = e.message ?: "Calculation error"
                }
            } finally {
                _isCalculating.value = false
            }
        }
    }

    /** Call after tablets are ready to trigger initial calculation if birth data already set. */
    fun onTabletsReady() {
        if (_birthData.value != null) recalculate()
    }

    init {
        // Restore persisted inputs, if any.
        if (prefs.contains(KEY_BIRTH_YEAR)) {
            _birthData.value = BirthData(
                year = prefs.getInt(KEY_BIRTH_YEAR, 0),
                month = prefs.getInt(KEY_BIRTH_MONTH, 1),
                day = prefs.getInt(KEY_BIRTH_DAY, 1),
                bornBeforeSunrise = prefs.getBoolean(KEY_BEFORE_SUNRISE, false)
            )
        }
        val savedTarget = prefs.getLong(KEY_TARGET_EPOCH_DAY, Long.MIN_VALUE)
        if (savedTarget != Long.MIN_VALUE) {
            _targetDate.value = LocalDate.ofEpochDay(savedTarget)
        }
        viewModelScope.launch(Dispatchers.Default) {
            tablets = SpreadEngine.getTablets()
            _tabletsReady.value = true
            if (_birthData.value != null) recalculate()
        }
    }

    private companion object {
        const val KEY_BIRTH_YEAR = "birth_year"
        const val KEY_BIRTH_MONTH = "birth_month"
        const val KEY_BIRTH_DAY = "birth_day"
        const val KEY_BEFORE_SUNRISE = "born_before_sunrise"
        const val KEY_TARGET_EPOCH_DAY = "target_epoch_day"
    }
}
