-- -------------------------------------
-- DOMAIN: USERS & SOCIAL
-- -------------------------------------

CREATE EXTENSION IF NOT EXISTS pg_graphql;

CREATE TYPE subscription_tier AS ENUM ('FREE', 'PREMIUM', 'FAMILY');

CREATE TABLE "User" (
  "uid" UUID PRIMARY KEY DEFAULT auth.uid(),
  "username" TEXT UNIQUE NOT NULL,
  "email" TEXT UNIQUE NOT NULL,
  "displayName" TEXT,
  "avatarUrl" TEXT,
  "subscriptionTier" subscription_tier NOT NULL DEFAULT 'FREE',
  "region" TEXT,
  "favoriteArtists" TEXT[],
  "favoriteGenres" TEXT[],
  "createdAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
ALTER TABLE "User" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "AuthIdentity" (
  "provider" TEXT NOT NULL,
  "providerSubject" TEXT NOT NULL,
  "userId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "createdAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
  PRIMARY KEY ("provider", "providerSubject")
);
ALTER TABLE "AuthIdentity" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "UserSettings" (
  "userId" UUID PRIMARY KEY REFERENCES "User"("uid") ON DELETE CASCADE,
  "isPremium" BOOLEAN NOT NULL DEFAULT false,
  "theme" TEXT NOT NULL DEFAULT 'dark',
  "parentalControlsEnabled" BOOLEAN NOT NULL DEFAULT false,
  "notificationsEnabled" BOOLEAN NOT NULL DEFAULT true,
  "appsDevicesEnabled" BOOLEAN NOT NULL DEFAULT true,
  "offlineMode" BOOLEAN NOT NULL DEFAULT false,
  "stripeCustomerId" TEXT
);
ALTER TABLE "UserSettings" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "PaymentHistory" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "userId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "amount" NUMERIC NOT NULL,
  "currency" TEXT NOT NULL DEFAULT 'usd',
  "status" TEXT NOT NULL,
  "stripeInvoiceId" TEXT,
  "createdAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
ALTER TABLE "PaymentHistory" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "Playlist" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "name" TEXT NOT NULL,
  "description" TEXT,
  "ownerId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "isPublic" BOOLEAN NOT NULL DEFAULT true,
  "isCollaborative" BOOLEAN NOT NULL DEFAULT false,
  "coverUrl" TEXT,
  "createdAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
ALTER TABLE "Playlist" ENABLE ROW LEVEL SECURITY;

-- -------------------------------------
-- DOMAIN: MUSIC CATALOG
-- -------------------------------------

CREATE TABLE "Artist" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "name" TEXT NOT NULL,
  "bio" TEXT,
  "monthlyListeners" INTEGER,
  "imageUrl" TEXT
);
ALTER TABLE "Artist" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "Album" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "title" TEXT NOT NULL,
  "primaryArtistId" UUID NOT NULL REFERENCES "Artist"("id") ON DELETE CASCADE,
  "releaseDate" DATE,
  "label" TEXT,
  "coverUrl" TEXT
);
ALTER TABLE "Album" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "Track" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "title" TEXT NOT NULL,
  "albumId" UUID REFERENCES "Album"("id") ON DELETE SET NULL,
  "durationMs" INTEGER NOT NULL DEFAULT 0,
  "isrcCode" TEXT UNIQUE,
  "audioUrl" TEXT NOT NULL,
  "coverUrl" TEXT,
  "playCount" BIGINT NOT NULL DEFAULT 0,
  
  -- Lyria-specific AI Generation Metadata
  "prompt" TEXT,
  "videoUrl" TEXT,
  "lyrics" TEXT,
  "visibility" TEXT NOT NULL DEFAULT 'public',
  "ownerId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "isCommunity" BOOLEAN NOT NULL DEFAULT false,
  "createdAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
ALTER TABLE "Track" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "PlaylistEntry" (
  "playlistId" UUID NOT NULL REFERENCES "Playlist"("id") ON DELETE CASCADE,
  "trackId" UUID NOT NULL REFERENCES "Track"("id") ON DELETE CASCADE,
  "addedById" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "orderIndex" INTEGER,
  "addedAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
  PRIMARY KEY ("playlistId", "trackId")
);
ALTER TABLE "PlaylistEntry" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "CoverArt" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "trackId" UUID NOT NULL REFERENCES "Track"("id") ON DELETE CASCADE,
  "imageUrl" TEXT NOT NULL,
  "promptUsed" TEXT,
  "stylePreset" TEXT,
  "createdAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
ALTER TABLE "CoverArt" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "MusicVideo" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "trackId" UUID NOT NULL REFERENCES "Track"("id") ON DELETE CASCADE,
  "videoUrl" TEXT NOT NULL,
  "promptUsed" TEXT,
  "motionPreset" TEXT,
  "createdAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
ALTER TABLE "MusicVideo" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "TrackArtist" (
  "trackId" UUID NOT NULL REFERENCES "Track"("id") ON DELETE CASCADE,
  "artistId" UUID NOT NULL REFERENCES "Artist"("id") ON DELETE CASCADE,
  "role" TEXT NOT NULL,
  PRIMARY KEY ("trackId", "artistId")
);
ALTER TABLE "TrackArtist" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "LikedTrack" (
  "userId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "trackId" UUID NOT NULL REFERENCES "Track"("id") ON DELETE CASCADE,
  "addedAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
  PRIMARY KEY ("userId", "trackId")
);
ALTER TABLE "LikedTrack" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "BookmarkedTrack" (
  "userId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "trackId" UUID NOT NULL REFERENCES "Track"("id") ON DELETE CASCADE,
  "addedAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
  PRIMARY KEY ("userId", "trackId")
);
ALTER TABLE "BookmarkedTrack" ENABLE ROW LEVEL SECURITY;

-- -------------------------------------
-- DOMAIN: PODCASTS CATALOG
-- -------------------------------------

CREATE TABLE "Show" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "title" TEXT NOT NULL,
  "publisher" TEXT NOT NULL,
  "description" TEXT,
  "rssFeedUrl" TEXT,
  "coverUrl" TEXT,
  "isExclusive" BOOLEAN NOT NULL DEFAULT false,
  "storyContext" TEXT
);
ALTER TABLE "Show" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "Episode" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "showId" UUID NOT NULL REFERENCES "Show"("id") ON DELETE CASCADE,
  "title" TEXT NOT NULL,
  "description" TEXT,
  "publishDate" TIMESTAMP WITH TIME ZONE,
  "durationMs" INTEGER NOT NULL,
  "audioUrl" TEXT NOT NULL,
  "coverUrl" TEXT
);
ALTER TABLE "Episode" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "UserEpisodeProgress" (
  "userId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "episodeId" UUID NOT NULL REFERENCES "Episode"("id") ON DELETE CASCADE,
  "progressMs" INTEGER NOT NULL,
  "lastPlayedAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
  PRIMARY KEY ("userId", "episodeId")
);
ALTER TABLE "UserEpisodeProgress" ENABLE ROW LEVEL SECURITY;

-- -------------------------------------
-- DOMAIN: AUDIOBOOKS CATALOG
-- -------------------------------------

CREATE TABLE "Author" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "name" TEXT NOT NULL,
  "bio" TEXT
);
ALTER TABLE "Author" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "Audiobook" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "title" TEXT NOT NULL,
  "authorId" UUID NOT NULL REFERENCES "Author"("id") ON DELETE CASCADE,
  "narrator" TEXT,
  "isbn" TEXT,
  "coverUrl" TEXT,
  "totalDurationMs" INTEGER,
  "storyContext" TEXT
);
ALTER TABLE "Audiobook" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "Chapter" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "audiobookId" UUID NOT NULL REFERENCES "Audiobook"("id") ON DELETE CASCADE,
  "title" TEXT NOT NULL,
  "chapterNumber" INTEGER NOT NULL,
  "durationMs" INTEGER NOT NULL,
  "audioUrl" TEXT NOT NULL
);
ALTER TABLE "Chapter" ENABLE ROW LEVEL SECURITY;

-- -------------------------------------
-- CATEGORIES & TAXONOMY
-- -------------------------------------

CREATE TYPE category_type AS ENUM ('GENRE', 'MOOD', 'ACTIVITY');

CREATE TABLE "Category" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "name" TEXT UNIQUE NOT NULL,
  "type" category_type NOT NULL,
  "colorHex" TEXT,
  "imageUrl" TEXT
);
ALTER TABLE "Category" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "MusicCategory" (
  "trackId" UUID NOT NULL REFERENCES "Track"("id") ON DELETE CASCADE,
  "categoryId" UUID NOT NULL REFERENCES "Category"("id") ON DELETE CASCADE,
  PRIMARY KEY ("trackId", "categoryId")
);
ALTER TABLE "MusicCategory" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "PodcastCategory" (
  "showId" UUID NOT NULL REFERENCES "Show"("id") ON DELETE CASCADE,
  "categoryId" UUID NOT NULL REFERENCES "Category"("id") ON DELETE CASCADE,
  PRIMARY KEY ("showId", "categoryId")
);
ALTER TABLE "PodcastCategory" ENABLE ROW LEVEL SECURITY;

-- -------------------------------------
-- PREMIUM & APP CONTENT
-- -------------------------------------

CREATE TABLE "SubscriptionPlan" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "name" TEXT NOT NULL,
  "tier" subscription_tier UNIQUE NOT NULL,
  "priceMonthly" NUMERIC NOT NULL,
  "priceAnnually" NUMERIC NOT NULL,
  "description" TEXT NOT NULL,
  "isActive" BOOLEAN NOT NULL DEFAULT true
);
ALTER TABLE "SubscriptionPlan" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "SubscriptionFeature" (
  "planId" UUID NOT NULL REFERENCES "SubscriptionPlan"("id") ON DELETE CASCADE,
  "feature" TEXT NOT NULL,
  PRIMARY KEY ("planId", "feature")
);
ALTER TABLE "SubscriptionFeature" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "FaqItem" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "question" TEXT NOT NULL,
  "answer" TEXT NOT NULL,
  "orderIndex" INTEGER NOT NULL
);
ALTER TABLE "FaqItem" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "AiPreset" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "name" TEXT NOT NULL,
  "promptFragment" TEXT NOT NULL,
  "imageUrl" TEXT,
  "isActive" BOOLEAN NOT NULL DEFAULT true
);
ALTER TABLE "AiPreset" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "FeatureHighlight" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "iconName" TEXT NOT NULL,
  "title" TEXT NOT NULL,
  "description" TEXT NOT NULL
);
ALTER TABLE "FeatureHighlight" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "HomeSection" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "title" TEXT NOT NULL,
  "orderIndex" INTEGER NOT NULL,
  "route" TEXT NOT NULL
);
ALTER TABLE "HomeSection" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "Instrument" (
  "name" TEXT PRIMARY KEY,
  "iconUrl" TEXT
);
ALTER TABLE "Instrument" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "JamSessionHistory" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "roomId" TEXT NOT NULL,
  "gameMode" TEXT NOT NULL,
  "hostId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "participantCount" INTEGER NOT NULL DEFAULT 1,
  "endedAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
ALTER TABLE "JamSessionHistory" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "ChatMessage" (
  "id" UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  "userId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "sender" TEXT NOT NULL,
  "text" TEXT NOT NULL,
  "createdAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
ALTER TABLE "ChatMessage" ENABLE ROW LEVEL SECURITY;

CREATE TABLE "PlayHistory" (
  "userId" UUID NOT NULL REFERENCES "User"("uid") ON DELETE CASCADE,
  "trackId" UUID NOT NULL REFERENCES "Track"("id") ON DELETE CASCADE,
  "createdAt" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
  PRIMARY KEY ("userId", "trackId", "createdAt")
);
ALTER TABLE "PlayHistory" ENABLE ROW LEVEL SECURITY;

-- Base RLS Policies (Allow all for development, but restricts properly later)
-- Note: Since the user specifically wants this fully automated and secure, 
-- in Supabase we can write standard RLS policies.
-- For now we allow authenticated reads on everything and writes based on ownership.

-- Basic read all for public data
CREATE POLICY "Public Read Access" ON "Artist" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "Album" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "Show" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "Episode" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "Audiobook" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "Chapter" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "Category" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "SubscriptionPlan" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "SubscriptionFeature" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "FaqItem" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "AiPreset" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "FeatureHighlight" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "HomeSection" FOR SELECT USING (true);
CREATE POLICY "Public Read Access" ON "Instrument" FOR SELECT USING (true);

-- Tracks: public if visibility is public, or owner
CREATE POLICY "Public Read Access" ON "Track" FOR SELECT USING (visibility = 'public' OR (select auth.uid()) = "ownerId");
CREATE POLICY "Owner Insert Access" ON "Track" FOR INSERT TO authenticated WITH CHECK ((select auth.uid()) = "ownerId");

-- User data: read/write own data
CREATE POLICY "User Select Own" ON "User" FOR SELECT TO authenticated USING ((select auth.uid()) = "uid");
CREATE POLICY "User Update Own" ON "User" FOR UPDATE TO authenticated USING ((select auth.uid()) = "uid") WITH CHECK ((select auth.uid()) = "uid");

CREATE POLICY "UserSettings Select Own" ON "UserSettings" FOR SELECT TO authenticated USING ((select auth.uid()) = "userId");
CREATE POLICY "UserSettings Update Own" ON "UserSettings" FOR UPDATE TO authenticated USING ((select auth.uid()) = "userId") WITH CHECK ((select auth.uid()) = "userId");

-- Realtime enabling for tables that need it (Chat, JamSessionHistory)
alter publication supabase_realtime add table "ChatMessage";
alter publication supabase_realtime add table "JamSessionHistory";
