package com.dertefter.wearable.settings.presentation

sealed class Event {
    object OnNavigateToGitRepo : Event()

    object CloseDialog : Event()

    data class ShowDialog (val isSuccessful: Boolean)  : Event()


}
