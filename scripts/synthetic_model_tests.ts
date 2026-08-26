import { createClient } from '@supabase/supabase-js';

const SUPABASE_URL = process.env.SUPABASE_URL;
const SUPABASE_ANON_KEY = process.env.SUPABASE_ANON_KEY;
const TEST_EMAIL = process.env.TEST_EMAIL;
const TEST_PASSWORD = process.env.TEST_PASSWORD;

async function runTests() {
  if (!SUPABASE_URL || !SUPABASE_ANON_KEY || !TEST_EMAIL || !TEST_PASSWORD) {
    console.error('Missing required environment variables: SUPABASE_URL, SUPABASE_ANON_KEY, TEST_EMAIL, TEST_PASSWORD');
    process.exit(1);
  }

  const supabase = createClient(SUPABASE_URL, SUPABASE_ANON_KEY);
  console.log('Authenticating...');
  const { data: authData, error: authError } = await supabase.auth.signInWithPassword({
    email: TEST_EMAIL,
    password: TEST_PASSWORD
  });

  if (authError || !authData.session) {
    console.error('Auth Failed:', authError);
    process.exit(1);
  }
  
  const token = authData.session.access_token;
  console.log('Authenticated successfully.');

  let allPassed = true;

  async function testFunction(name: string, payload: any, validate: (data: any) => void) {
    try {
      console.log(`\nTesting ${name}...`);
      const { data, error } = await supabase.functions.invoke(name, {
        body: payload,
        headers: { Authorization: `Bearer ${token}` }
      });
      if (error) throw error;
      validate(data);
      console.log(`✅ ${name} passed.`);
    } catch (e: any) {
      console.error(`❌ ${name} failed:`, e?.message || String(e));
      allPassed = false;
    }
  }

  await testFunction('generate-narrative', { prompt: 'A short story about a brave knight' }, (data) => {
    if (!data?.text || !data?.audioUrl) throw new Error('Missing text or audioUrl in response');
  });

  await testFunction('generate-cover', { prompt: 'A cinematic landscape', style: 'digital art' }, (data) => {
    if (!data?.url) throw new Error('Missing cover URL in response');
  });

  await testFunction('generate-full-track', { prompt: 'A classical symphony' }, (data) => {
    if (!data?.audioUrl) throw new Error('Missing audioUrl in response');
  });

  await testFunction('generate-video', { prompt: 'A highly detailed music video' }, (data) => {
    if (!data?.url) throw new Error('Missing video URL in response');
    if (data.provider !== 'veo') throw new Error(`Primary API (Veo) failed. Fallback provider used: ${data.provider}`);
  });

  await testFunction('chat-message', { message: 'Hello' }, (data) => {
    if (!data?.text) throw new Error('Missing text response');
  });

  // Test real-time tokens (assuming gemini-live uses get-live-token)
  await testFunction('get-live-token', {}, (data) => {
    if (!data?.token) throw new Error('Missing live token');
  });

  if (!allPassed) {
    console.error('\n❌ Some tests failed.');
    process.exit(1);
  } else {
    console.log('\n🎉 All synthetic models executed successfully.');
    process.exit(0);
  }
}

runTests();
