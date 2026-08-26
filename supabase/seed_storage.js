import { createClient } from '@supabase/supabase-js'
import fs from 'fs'

const supabase = createClient(
  process.env.SUPABASE_URL,
  process.env.SUPABASE_SERVICE_ROLE_KEY
)

async function seed() {
  const { data: buckets, error: getBucketsError } = await supabase.storage.listBuckets()
  if (getBucketsError) {
    console.error('Error listing buckets:', getBucketsError)
    process.exit(1)
  }
  const mediaBucketExists = buckets.find(b => b.name === 'media')
  
  if (!mediaBucketExists) {
    const { data, error } = await supabase.storage.createBucket('media', {
      public: true
    })
    if (error) {
      console.error('Error creating media bucket:', error)
      process.exit(1)
    }
    console.log('Created media bucket')
  }

  const fileData = fs.readFileSync('/home/shaolin/lyria/preview_track.m4a')
  const { data, error } = await supabase.storage.from('media').upload('base_track.m4a', fileData, {
    contentType: 'audio/mp4',
    upsert: true
  })
  if (error) {
    console.error('Error uploading base track:', error)
    process.exit(1)
  }
  console.log('Successfully uploaded base_track.m4a')
}
seed()
