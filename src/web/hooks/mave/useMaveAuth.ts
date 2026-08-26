import { useCallback } from 'react';
import { supabase } from '../../lib/supabase';

/**
 * Provides auth utilities for Mave hooks.
 * Returns the Supabase session access_token, which is accepted by:
 *  - Supabase edge functions (Authorization: Bearer <token>)
 *  - supabase.functions.invoke (automatically attached)
 */
export function useMaveAuth() {
  const getBaseUrl = useCallback(() => {
    return (import.meta.env.VITE_API_URL as string) || 'http://127.0.0.1:8081';
  }, []);

  const getAuthToken = useCallback(async (): Promise<string | undefined> => {
    try {
      const { data: { session } } = await supabase.auth.getSession();
      return session?.access_token ?? undefined;
    } catch {
      return undefined;
    }
  }, []);

  return { getBaseUrl, getAuthToken };
}
