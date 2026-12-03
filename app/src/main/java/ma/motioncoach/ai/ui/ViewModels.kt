package ma.motioncoach.ai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ma.motioncoach.ai.data.MotionRepository
import ma.motioncoach.ai.data.ProfileEntity
import ma.motioncoach.ai.data.RepEntity
import ma.motioncoach.ai.data.SessionEntity

class HomeViewModel(repo: MotionRepository) : ViewModel() {
    val profile = repo.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val recent = repo.recentSessions(5).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class ProfileViewModel(private val repo: MotionRepository) : ViewModel() {
    val profile = repo.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(profile: ProfileEntity) = viewModelScope.launch { repo.saveProfile(profile) }
    fun deleteAll() = viewModelScope.launch { repo.deleteAllData() }
}

class HistoryViewModel(private val repo: MotionRepository) : ViewModel() {
    val sessions = repo.allSessions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun delete(id: Long) = viewModelScope.launch { repo.deleteSession(id) }
}

data class SummaryData(
    val session: SessionEntity,
    val reps: List<RepEntity>,
    val previous: SessionEntity?,
)

class SummaryViewModel(private val repo: MotionRepository, sessionId: Long) : ViewModel() {
    private val _data = MutableStateFlow<SummaryData?>(null)
    val data: StateFlow<SummaryData?> = _data.asStateFlow()

    init {
        viewModelScope.launch {
            val s = repo.session(sessionId) ?: return@launch
            _data.value = SummaryData(s, repo.reps(sessionId), repo.previous(s))
        }
    }

    suspend fun csv(): String = _data.value?.let { repo.exportCsv(it.session.id) } ?: ""
}
