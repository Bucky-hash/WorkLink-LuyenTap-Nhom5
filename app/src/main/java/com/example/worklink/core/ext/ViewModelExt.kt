package com.example.worklink.core.ext

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/** Factory một dòng cho ViewModel có tham số: simpleViewModelFactory { MyViewModel(repo) }. */
fun simpleViewModelFactory(builder: () -> ViewModel): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = builder() as T
    }
