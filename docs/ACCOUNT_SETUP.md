# WaveDeck account setup (Supabase + Google)

WaveDeck signs users in with **Google through Supabase Auth** and backs up their custom EQ presets
in the Supabase database. Row level security lets each user read and write only their own row.

Until the steps below are done the app builds and runs normally, with sign-in turned off. The
equalizer, 8D audio, radio and music never need an account.

## 1. Supabase project

1. Create a project at <https://supabase.com/dashboard>.
2. **SQL Editor:** paste and run `supabase/migrations/20261226000000_accounts.sql`.
3. **Authentication > URL Configuration > Redirect URLs:** add
   `com.aistudio.wavedeck.fmxrqt://auth-callback`, and set the **Site URL** to the same address. Failed
   or expired sign-ins go to the Site URL, so otherwise users end up on a dead `localhost` page.

## 2. Google sign-in

1. In <https://console.cloud.google.com> (APIs & Services), set up the OAuth consent screen, then
   create an **OAuth client ID** of type **Web application**. Under *Authorized redirect URIs* add
   `https://<project-ref>.supabase.co/auth/v1/callback`.
2. In Supabase, **Authentication > Sign In / Providers > Google:** turn it on and paste the client
   ID and secret.

## 3. App config

Create `.env` in the project folder (git-ignored):

```
SUPABASE_URL=https://<project-ref>.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_...
```

Both are in the Supabase dashboard under **Project Settings > API Keys**. Never put the secret or
`service_role` key in the app: it skips row level security. The app refuses such keys.

For GitHub release builds, add the same two values as Actions secrets named `SUPABASE_URL` and
`SUPABASE_PUBLISHABLE_KEY`.
