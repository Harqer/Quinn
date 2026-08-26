-- =====================================================
-- RLS completion, usage counters, and signup trigger
-- =====================================================

-- -------------------------------------
-- 1. Usage counters (referenced by edge functions)
-- -------------------------------------

CREATE TABLE IF NOT EXISTS "UsageCounters" (
  "userId" UUID PRIMARY KEY REFERENCES "User"("uid") ON DELETE CASCADE,
  "generation_count" INTEGER NOT NULL DEFAULT 0,
  "usage_count" INTEGER NOT NULL DEFAULT 0,
  "updatedAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
ALTER TABLE "UsageCounters" ENABLE ROW LEVEL SECURITY;

CREATE POLICY "UsageCounters Select Own" ON "UsageCounters"
  FOR SELECT TO authenticated USING ((select auth.uid()) = "userId");

-- Atomic increment RPCs. Caller must be the user (or service_role).
CREATE OR REPLACE FUNCTION public.increment_generation_count(user_id UUID, amount INTEGER DEFAULT 1)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  IF auth.uid() IS DISTINCT FROM user_id AND current_setting('role') <> 'service_role' THEN
    RAISE EXCEPTION 'Not allowed to update another user''s counter';
  END IF;
  INSERT INTO public."UsageCounters" ("userId", "generation_count")
  VALUES (user_id, amount)
  ON CONFLICT ("userId") DO UPDATE
    SET "generation_count" = public."UsageCounters"."generation_count" + amount,
        "updatedAt" = NOW();
END;
$$;

CREATE OR REPLACE FUNCTION public.increment_usage_count(user_id UUID, amount INTEGER DEFAULT 1)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  IF auth.uid() IS DISTINCT FROM user_id AND current_setting('role') <> 'service_role' THEN
    RAISE EXCEPTION 'Not allowed to update another user''s counter';
  END IF;
  INSERT INTO public."UsageCounters" ("userId", "usage_count")
  VALUES (user_id, amount)
  ON CONFLICT ("userId") DO UPDATE
    SET "usage_count" = public."UsageCounters"."usage_count" + amount,
        "updatedAt" = NOW();
END;
$$;

REVOKE ALL ON FUNCTION public.increment_generation_count(UUID, INTEGER) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.increment_usage_count(UUID, INTEGER) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.increment_generation_count(UUID, INTEGER) TO authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.increment_usage_count(UUID, INTEGER) TO authenticated, service_role;

-- -------------------------------------
-- 2. Auto-create User + UserSettings rows on signup
-- -------------------------------------

CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  base_username TEXT;
  candidate TEXT;
BEGIN
  base_username := coalesce(
    new.raw_user_meta_data->>'username',
    split_part(new.email, '@', 1),
    'user'
  );
  candidate := base_username || '_' || substr(replace(new.id::text, '-', ''), 1, 6);

  INSERT INTO public."User" ("uid", "username", "email", "displayName", "avatarUrl")
  VALUES (
    new.id,
    candidate,
    new.email,
    coalesce(new.raw_user_meta_data->>'full_name', new.raw_user_meta_data->>'name'),
    new.raw_user_meta_data->>'avatar_url'
  )
  ON CONFLICT ("uid") DO NOTHING;

  INSERT INTO public."UserSettings" ("userId")
  VALUES (new.id)
  ON CONFLICT ("userId") DO NOTHING;

  RETURN new;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
  AFTER INSERT ON auth.users
  FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- -------------------------------------
-- 3. Harden existing policies (UPDATE needs WITH CHECK)
-- -------------------------------------

DROP POLICY IF EXISTS "User Update Own" ON "User";
CREATE POLICY "User Update Own" ON "User"
  FOR UPDATE TO authenticated
  USING ((select auth.uid()) = "uid")
  WITH CHECK ((select auth.uid()) = "uid");

DROP POLICY IF EXISTS "UserSettings Update Own" ON "UserSettings";
CREATE POLICY "UserSettings Update Own" ON "UserSettings"
  FOR UPDATE TO authenticated
  USING ((select auth.uid()) = "userId")
  WITH CHECK ((select auth.uid()) = "userId");

-- Track: owners can manage their generated tracks
DROP POLICY IF EXISTS "Owner Insert Access" ON "Track";
CREATE POLICY "Owner Insert Access" ON "Track"
  FOR INSERT TO authenticated WITH CHECK ((select auth.uid()) = "ownerId");

CREATE POLICY "Owner Update Access" ON "Track"
  FOR UPDATE TO authenticated
  USING ((select auth.uid()) = "ownerId")
  WITH CHECK ((select auth.uid()) = "ownerId");

CREATE POLICY "Owner Delete Access" ON "Track"
  FOR DELETE TO authenticated USING ((select auth.uid()) = "ownerId");

-- -------------------------------------
-- 4. Public catalog read policies
-- -------------------------------------

CREATE POLICY "Public Read Access" ON "Author" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "CoverArt" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "MusicVideo" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "TrackArtist" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "MusicCategory" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "PodcastCategory" FOR SELECT USING (true);

-- -------------------------------------
-- 5. Playlists & entries
-- -------------------------------------

CREATE POLICY "Playlist Read" ON "Playlist"
  FOR SELECT USING (
    "isPublic" OR (select auth.uid()) = "ownerId"
  );

CREATE POLICY "Playlist Insert Own" ON "Playlist"
  FOR INSERT TO authenticated WITH CHECK ((select auth.uid()) = "ownerId");

CREATE POLICY "Playlist Update Own" ON "Playlist"
  FOR UPDATE TO authenticated
  USING ((select auth.uid()) = "ownerId")
  WITH CHECK ((select auth.uid()) = "ownerId");

CREATE POLICY "Playlist Delete Own" ON "Playlist"
  FOR DELETE TO authenticated USING ((select auth.uid()) = "ownerId");

CREATE POLICY "PlaylistEntry Read" ON "PlaylistEntry"
  FOR SELECT USING (
    EXISTS (
      SELECT 1 FROM "Playlist" p
      WHERE p."id" = "playlistId"
        AND (p."isPublic" OR p."ownerId" = (select auth.uid()))
    )
  );

CREATE POLICY "PlaylistEntry Insert" ON "PlaylistEntry"
  FOR INSERT TO authenticated
  WITH CHECK (
    (select auth.uid()) = "addedById"
    AND EXISTS (
      SELECT 1 FROM "Playlist" p
      WHERE p."id" = "playlistId"
        AND (
          p."ownerId" = (select auth.uid())
          OR (p."isCollaborative" AND p."isPublic")
        )
    )
  );

CREATE POLICY "PlaylistEntry Update" ON "PlaylistEntry"
  FOR UPDATE TO authenticated
  USING (
    EXISTS (
      SELECT 1 FROM "Playlist" p
      WHERE p."id" = "playlistId" AND p."ownerId" = (select auth.uid())
    ) OR (select auth.uid()) = "addedById"
  )
  WITH CHECK (
    EXISTS (
      SELECT 1 FROM "Playlist" p
      WHERE p."id" = "playlistId" AND p."ownerId" = (select auth.uid())
    ) OR (select auth.uid()) = "addedById"
  );

CREATE POLICY "PlaylistEntry Delete" ON "PlaylistEntry"
  FOR DELETE TO authenticated
  USING (
    EXISTS (
      SELECT 1 FROM "Playlist" p
      WHERE p."id" = "playlistId" AND p."ownerId" = (select auth.uid())
    ) OR (select auth.uid()) = "addedById"
  );

-- -------------------------------------
-- 6. Per-user data tables
-- -------------------------------------

CREATE POLICY "LikedTrack All Own" ON "LikedTrack"
  FOR ALL TO authenticated
  USING ((select auth.uid()) = "userId")
  WITH CHECK ((select auth.uid()) = "userId");

CREATE POLICY "BookmarkedTrack All Own" ON "BookmarkedTrack"
  FOR ALL TO authenticated
  USING ((select auth.uid()) = "userId")
  WITH CHECK ((select auth.uid()) = "userId");

CREATE POLICY "UserEpisodeProgress All Own" ON "UserEpisodeProgress"
  FOR ALL TO authenticated
  USING ((select auth.uid()) = "userId")
  WITH CHECK ((select auth.uid()) = "userId");

CREATE POLICY "PlayHistory Select Own" ON "PlayHistory"
  FOR SELECT TO authenticated USING ((select auth.uid()) = "userId");

CREATE POLICY "PlayHistory Insert Own" ON "PlayHistory"
  FOR INSERT TO authenticated WITH CHECK ((select auth.uid()) = "userId");

CREATE POLICY "PlayHistory Delete Own" ON "PlayHistory"
  FOR DELETE TO authenticated USING ((select auth.uid()) = "userId");

CREATE POLICY "ChatMessage Select Own" ON "ChatMessage"
  FOR SELECT TO authenticated USING ((select auth.uid()) = "userId");

CREATE POLICY "ChatMessage Insert Own" ON "ChatMessage"
  FOR INSERT TO authenticated WITH CHECK ((select auth.uid()) = "userId");

CREATE POLICY "ChatMessage Delete Own" ON "ChatMessage"
  FOR DELETE TO authenticated USING ((select auth.uid()) = "userId");

CREATE POLICY "JamSessionHistory Select Own" ON "JamSessionHistory"
  FOR SELECT TO authenticated USING ((select auth.uid()) = "hostId");

CREATE POLICY "JamSessionHistory Insert Own" ON "JamSessionHistory"
  FOR INSERT TO authenticated WITH CHECK ((select auth.uid()) = "hostId");

-- Payment history: read-only for users; writes happen via service_role (Stripe webhook)
CREATE POLICY "PaymentHistory Select Own" ON "PaymentHistory"
  FOR SELECT TO authenticated USING ((select auth.uid()) = "userId");

-- Auth identities: read-only for users; linking happens server-side
CREATE POLICY "AuthIdentity Select Own" ON "AuthIdentity"
  FOR SELECT TO authenticated USING ((select auth.uid()) = "userId");
