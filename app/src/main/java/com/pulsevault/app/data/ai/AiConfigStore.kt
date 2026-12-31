package com.pulsevault.app.data.ai

import com.pulsevault.app.domain.ai.AiConfig

interface AiConfigStore {
    fun load(): AiConfig
    fun save(config: AiConfig)
    fun clear()
}

class InMemoryAiConfigStore(
    private var config: AiConfig = AiConfig()
) : AiConfigStore {
    override fun load(): AiConfig = config
    override fun save(config: AiConfig) {
        this.config = config
    }
    override fun clear() {
        this.config = AiConfig()
    }
}
