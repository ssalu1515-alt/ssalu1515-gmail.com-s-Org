import { v } from "convex/values";
import { mutation, query } from "./_generated/server";
import { clip, currentUser, requireIdentity } from "./lib";

/**
 * Creates or refreshes the signed-in user's profile. Who the user is comes only from the
 * verified Clerk token; the optional profile fields are display info from the app and are used
 * only when the token does not carry them.
 */
export const store = mutation({
  args: {
    name: v.optional(v.string()),
    email: v.optional(v.string()),
    imageUrl: v.optional(v.string()),
  },
  handler: async (ctx, args) => {
    const identity = await requireIdentity(ctx);
    const now = Date.now();
    const profile = {
      name: clip(identity.name ?? args.name, 120),
      email: clip(identity.email ?? args.email, 254),
      imageUrl: clip(identity.pictureUrl ?? args.imageUrl, 2048),
    };
    const existing = await ctx.db
      .query("users")
      .withIndex("by_token", (q) => q.eq("tokenIdentifier", identity.tokenIdentifier))
      .unique();
    if (existing) {
      await ctx.db.patch(existing._id, { ...profile, lastSignInAt: now });
      return existing._id;
    }
    return await ctx.db.insert("users", {
      tokenIdentifier: identity.tokenIdentifier,
      ...profile,
      createdAt: now,
      lastSignInAt: now,
    });
  },
});

/** The signed-in user's own profile. */
export const me = query({
  args: {},
  handler: async (ctx) => {
    const user = await currentUser(ctx);
    if (!user) return null;
    return { name: user.name, email: user.email, imageUrl: user.imageUrl };
  },
});

/**
 * Deletes everything WaveDeck stores for the signed-in user: their EQ preset backup and their
 * profile. Only the caller's own rows, found from the verified token, are touched.
 * (Google Play requires in-app account deletion.)
 */
export const deleteMe = mutation({
  args: {},
  handler: async (ctx) => {
    const user = await currentUser(ctx);
    if (!user) return null;
    const presets = await ctx.db
      .query("eqPresets")
      .withIndex("by_user", (q) => q.eq("userId", user._id))
      .collect();
    for (const row of presets) {
      await ctx.db.delete(row._id);
    }
    await ctx.db.delete(user._id);
    return null;
  },
});
