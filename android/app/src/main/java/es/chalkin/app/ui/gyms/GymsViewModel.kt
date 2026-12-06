package es.chalkin.app.ui.gyms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.GymEntity
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class GymsViewModel @Inject constructor(
    private val catalog: CatalogRepository,
) : ViewModel() {
    val gyms: StateFlow<List<GymEntity>> = catalog.gyms.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun grades(gymId: Int): Flow<List<GradeEntity>> = catalog.grades(gymId)

    fun refresh() {
        viewModelScope.launch { catalog.refresh() }
    }
}
