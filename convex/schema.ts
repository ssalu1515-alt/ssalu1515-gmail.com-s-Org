import { defineSchema, defineTable } from "convex/server";
import { v } from "convex/values";

export default defineSchema({
  users: defineTable({
    // Stable per-user id from the verified Clerk token. Never taken from client input.
    tokenIdentifier: v.string(),
    name: v.string(),
    email: v.string(),
    imageUrl: v.string(),
    createdAt: v.number(),
    lastSignInAt: v.number(),
  }).index("by_token", ["tokenIdentifier"]),

  eqPresets: defineTable({
    userId: v.id("users"),
    // The app's own JSON preset list, validated by the app when restored.
    presetsJson: v.string(),
    updatedAt: v.number(),
  }).index("by_user", ["userId"]),
});
