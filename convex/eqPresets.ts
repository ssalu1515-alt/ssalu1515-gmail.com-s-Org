import { v } from "convex/values";
import { mutation, query } from "./_generated/server";
import { currentUser } from "./lib";

const MAX_PRESETS_JSON_CHARS = 256 * 1024;

/** The signed-in user's backed-up EQ presets as the app's JSON list, or null if none. */
export const get = query({
  args: {},
  handler: async (ctx) => {
    const user = await currentUser(ctx);
    if (!user) return null;
    const row = await ctx.db
      .query("eqPresets")
      .withIndex("by_user", (q) => q.eq("userId", user._id))
      .unique();
    return row?.presetsJson ?? null;
  },
});

/** Replaces the signed-in user's EQ preset backup. Only ever writes the caller's own row. */
export const save = mutation({
  args: { presetsJson: v.string() },
  handler: async (ctx, { presetsJson }) => {
    if (presetsJson.length > MAX_PRESETS_JSON_CHARS) {
      throw new Error("Preset backup is too large");
    }
    let parsed: unknown;
    try {
      parsed = JSON.parse(presetsJson);
    } catch {
      throw new Error("Preset backup is not valid JSON");
    }
    if (!Array.isArray(parsed)) throw new Error("Preset backup must be a list");

    const user = await currentUser(ctx);
    if (!user) throw new Error("Profile missing: call users:store first");
    const existing = await ctx.db
      .query("eqPresets")
      .withIndex("by_user", (q) => q.eq("userId", user._id))
      .unique();
    const now = Date.now();
    if (existing) {
      await ctx.db.patch(existing._id, { presetsJson, updatedAt: now });
    } else {
      await ctx.db.insert("eqPresets", { userId: user._id, presetsJson, updatedAt: now });
    }
    return null;
  },
});
