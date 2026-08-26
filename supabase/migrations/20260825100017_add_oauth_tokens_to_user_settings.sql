ALTER TABLE "UserSettings"
ADD COLUMN "spotifyAccessToken" TEXT,
ADD COLUMN "spotifyRefreshToken" TEXT,
ADD COLUMN "spotifyExpiresAt" TIMESTAMP WITH TIME ZONE,
ADD COLUMN "youtubeAccessToken" TEXT,
ADD COLUMN "youtubeRefreshToken" TEXT,
ADD COLUMN "youtubeExpiresAt" TIMESTAMP WITH TIME ZONE;
