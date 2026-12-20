import { MutationCtx, QueryCtx } from "./_generated/server";

/** The verified identity of the caller, or an error if not signed in. */
export async function requireIdentity(ctx: QueryCtx | MutationCtx) {
  const identity = await ctx.auth.getUserIdentity();
  if (!identity) throw new Error("Not signed in");
  return identity;
}

/** The caller's own user row, or null if `users:store` has not run yet. */
export async function currentUser(ctx: QueryCtx | MutationCtx) {
  const identity = await requireIdentity(ctx);
  return await ctx.db
    .query("users")
    .withIndex("by_token", (q) => q.eq("tokenIdentifier", identity.tokenIdentifier))
    .unique();
}

export function clip(value: string | undefined, max: number): string {
  return (value ?? "").trim().slice(0, max);
}
