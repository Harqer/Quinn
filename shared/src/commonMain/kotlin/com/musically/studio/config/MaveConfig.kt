package com.musically.studio.config

/**
 * @AtomicLevel: Atom/Config
 * @SemanticPurpose: Centralized configuration and production stubs for Musically Studio.
 */
object MaveConfig {
    const val APP_NAME = "Mave"
    const val MAX_INTENT_PROMPT_LENGTH = 2_000
    
    // Feature Flags
    const val ENABLE_NEURAL_MESH_CACHING = false // Production Stub
    const val ENABLE_AR_PINPOINTS = false // Experimental
    
    // Centralized Backend Endpoints
    const val SUPABASE_REF = "crcvhdwxcjqpxxaezjna"
    const val SUPABASE_URL = "https://$SUPABASE_REF.supabase.co"
}

/**
 * A marker interface for production stubs that should be replaced during final rollout.
 */
interface ProductionStub
