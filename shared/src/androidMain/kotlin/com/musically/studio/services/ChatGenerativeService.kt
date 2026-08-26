package com.musically.studio.services

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

import javax.inject.Inject

class ChatGenerativeService @Inject constructor() {
    fun generateContentStream(prompt: String): Flow<Any> {
        return emptyFlow()
    }
}
