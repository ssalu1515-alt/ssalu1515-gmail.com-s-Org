# WaveDeck account setup (Clerk + Google + Convex)

WaveDeck signs users in with **Google through Clerk** and stores each user's profile and EQ
preset backup in **Convex**. Convex only accepts Clerk-issued tokens, and every Convex function
reads the user from that verified token, so one user can never see another user's data.

Until the steps below are done the app builds and runs normally, with sign-in turned off.

App identifiers used below:

| | Value |
|---|---|
| Package name | `com.aistudio.wavedeck.fmxrqt` |
| Debug key SHA-1 | `7F:61:2D:CC:8C:0E:4D:E3:42:1D:73:AD:45:4E:F7:51:64:04:3A:E3` |
| Debug key SHA-256 | `A7:46:A5:8A:41:67:4A:4B:31:DB:5D:73:7D:AA:14:13:57:30:0B:92:FC:0B:F0:1B:26:28:42:DD:C4:EB:57:41` |
| Release key SHA-1 | `0D:76:4A:D4:7F:F7:DA:D3:52:7F:90:CA:1A:84:A7:31:A9:73:EE:5B` |
| Release key SHA-256 | `09:34:86:05:0F:25:4D:D0:2A:01:7B:62:94:6D:02:A4:C8:0C:5E:B7:A4:49:CA:2A:A0:8D:34:55:44:9D:E4:BF` |

## 1. Clerk

1. Create an application at <https://dashboard.clerk.com>.
2. **Configure > SSO connections > Add connection > For all users > Google.** Turn on
   *Enable for sign-up and sign-in* and *Use custom credentials*. Copy the
   *Authorized Redirect URI* it shows.
3. **Configure > Native applications:** turn on the Native API, and add the Android app with the
   package name and both SHA-256 fingerprints above.
4. **Configure > Integrations > Convex:** activate it and copy the *Frontend API URL*
   (`https://<something>.clerk.accounts.dev`).
5. **API keys:** copy the *Publishable key* (`pk_test_...`).

## 2. Google Cloud (<https://console.cloud.google.com> > APIs & Services > Credentials)

1. Create an **OAuth client ID** of type **Android** with the package name and the **debug**
   SHA-1. Create a second Android client with the **release** SHA-1.
2. Create an **OAuth client ID** of type **Web application**. Add the Clerk redirect URI from
   step 1.2 under *Authorized redirect URIs*.
3. Paste the **Web** client ID and secret into the Clerk Google connection and save.

## 3. Convex

From the project folder:

```sh
npx convex dev
```

Log in when asked and create a project. This deploys `convex/` and prints the deployment URL
(`https://<name>.convex.cloud`). In the Convex dashboard, **Settings > Environment Variables**,
add `CLERK_JWT_ISSUER_DOMAIN` = the Clerk Frontend API URL from step 1.4, then let
`npx convex dev` redeploy. For production use `npx convex deploy`.

## 4. App config

Create `.env` in the project folder (git-ignored):

```
CLERK_PUBLISHABLE_KEY=pk_test_...
CONVEX_URL=https://<name>.convex.cloud
```

For GitHub release builds, add the same two values as Actions secrets named
`CLERK_PUBLISHABLE_KEY` and `CONVEX_URL`.

## Current setup (done)

- Clerk application: "My Application" (development instance `enabling-tetra-9594.clerk.accounts.dev`).
  Android app `com.aistudio.wavedeck.fmxrqt` registered with the debug and release SHA-256 fingerprints.
  Session token claim `aud: "convex"` added (what Clerk's Convex integration does).
- Google sign-in uses Clerk's shared development credentials through the browser flow
  (`CLERK_GOOGLE_ONE_TAP=false`). Native popup and "WaveDeck" branding on Google's page need your
  own Google Cloud OAuth clients set in Clerk.
- Convex project `wavedeck`, dev deployment `kindhearted-ocelot-935`
  (`https://kindhearted-ocelot-935.convex.cloud`), with `CLERK_JWT_ISSUER_DOMAIN` set.
  Push backend changes with `npx convex dev --once`.
