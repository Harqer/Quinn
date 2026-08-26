-- Migration: fix_anon_grants
-- Purpose: Revoke the blanket GRANT ALL TO anon that was set in
--          20260822111616_grant_privileges.sql, which defeated all RLS policies
--          by allowing unauthenticated writes to every table.
--
-- Strategy:
--   - anon: SELECT-only on public catalog tables (no PII, no user data)
--   - authenticated: governed entirely by RLS policies (no change here)
--   - service_role: keeps BYPASS RLS privilege (no change)

-- ============================================================================
-- Step 1: Revoke the blanket GRANT ALL from anon
-- ============================================================================
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM anon;
REVOKE ALL ON ALL SEQUENCES IN SCHEMA public FROM anon;
REVOKE ALL ON ALL ROUTINES IN SCHEMA public FROM anon;

-- Also revoke from default privileges for future tables
ALTER DEFAULT PRIVILEGES IN SCHEMA public REVOKE ALL ON TABLES FROM anon;
ALTER DEFAULT PRIVILEGES IN SCHEMA public REVOKE ALL ON SEQUENCES FROM anon;
ALTER DEFAULT PRIVILEGES IN SCHEMA public REVOKE ALL ON ROUTINES FROM anon;

-- ============================================================================
-- Step 2: Grant anon SELECT on public catalog tables only
-- These tables contain no user PII and are safe for unauthenticated reads.
-- ============================================================================
GRANT SELECT ON TABLE public."Track"             TO anon;
GRANT SELECT ON TABLE public."Artist"            TO anon;
GRANT SELECT ON TABLE public."Album"             TO anon;
GRANT SELECT ON TABLE public."Show"              TO anon;
GRANT SELECT ON TABLE public."Episode"           TO anon;
GRANT SELECT ON TABLE public."Audiobook"         TO anon;
GRANT SELECT ON TABLE public."Chapter"           TO anon;
GRANT SELECT ON TABLE public."Category"          TO anon;
GRANT SELECT ON TABLE public."AiPreset"          TO anon;
GRANT SELECT ON TABLE public."SubscriptionPlan"  TO anon;
GRANT SELECT ON TABLE public."SubscriptionFeature" TO anon;
GRANT SELECT ON TABLE public."FaqItem"           TO anon;
GRANT SELECT ON TABLE public."FeatureHighlight"  TO anon;
GRANT SELECT ON TABLE public."HomeSection"       TO anon;
GRANT SELECT ON TABLE public."Instrument"        TO anon;
GRANT SELECT ON TABLE public."TrackArtist"       TO anon;

-- ============================================================================
-- Step 3: anon gets NO access to user-owned / PII tables.
-- These are governed exclusively by RLS for the `authenticated` role:
--   User, UserSettings, LikedTrack, BookmarkedTrack, PlayHistory,
--   PlaylistEntry, Playlist, ChatMessage, UsageCounters, PaymentHistory,
--   AuthIdentity, JamSessionHistory
-- (No GRANT statement needed — absence of grant = no access)
-- ============================================================================

-- ============================================================================
-- Step 4: Ensure authenticated role keeps full access for RLS policies to work.
-- RLS policies allow row-level filtering; the role-level grant just allows
-- the role to attempt the operation at all.
-- ============================================================================
GRANT ALL ON ALL TABLES IN SCHEMA public TO authenticated;
GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO authenticated;
GRANT ALL ON ALL ROUTINES IN SCHEMA public TO authenticated;

ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO authenticated;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO authenticated;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON ROUTINES TO authenticated;

-- service_role already has BYPASS RLS; no changes needed.
