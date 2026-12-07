package es.chalkin.app.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.UpdateRepository
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updates: UpdateRepository,
) : ViewModel() {
    val ui = updates.ui

    init {
        viewModelScope.launch { updates.check() }
    }

    fun checkNow() {
        viewModelScope.launch {
            updates.check(force = true, ignoreDismissed = true)
        }
    }

    fun openDialog() = updates.openDialog()

    fun dismiss() = updates.dismiss()
}
