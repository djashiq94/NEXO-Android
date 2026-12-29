import { createClient, type SupabaseClient } from "jsr:@supabase/supabase-js@2";
import { isSafeNexoIntegrationTestTarget } from "./_shared/integration_test_safety.ts";

function assert(condition: unknown, message: string): asserts condition { if (!condition) throw new Error(message); }
type Client = SupabaseClient<any, "public", any, any, any>;
async function rpc<T>(client: Client, name: string, params: Record<string, unknown> = {}): Promise<T> {
  const { data, error } = await client.rpc(name, params);
  if (error) throw new Error("RPC " + name + " failed: " + error.message);
  return data as T;
}
async function expectRpcError(client: Client, name: string, params: Record<string, unknown>, label: string) {
  const { error } = await client.rpc(name, params);
  assert(Boolean(error), label + " unexpectedly succeeded.");
}
async function signIn(email: string, password: string, label: string) {
  const client = createClient(supabaseUrl!, publishableKey!, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data, error } = await client.auth.signInWithPassword({ email, password });
  assert(!error && data.user && data.session, label + " sign-in failed.");
  return { client, userId: data.user.id };
}
const supabaseUrl = Deno.env.get("NEXO_MESSENGER_TEST_SUPABASE_URL");
const publishableKey = Deno.env.get("NEXO_MESSENGER_TEST_PUBLISHABLE_KEY");
const accountAEmail = Deno.env.get("NEXO_MESSENGER_TEST_ACCOUNT_A_EMAIL");
const accountAPassword = Deno.env.get("NEXO_MESSENGER_TEST_ACCOUNT_A_PASSWORD");
const accountBEmail = Deno.env.get("NEXO_MESSENGER_TEST_ACCOUNT_B_EMAIL");
const accountBPassword = Deno.env.get("NEXO_MESSENGER_TEST_ACCOUNT_B_PASSWORD");
const expectedA = Deno.env.get("NEXO_MESSENGER_TEST_ACCOUNT_A_USER_ID");
const expectedB = Deno.env.get("NEXO_MESSENGER_TEST_ACCOUNT_B_USER_ID");
const serviceRoleKey = Deno.env.get("NEXO_MESSENGER_TEST_SERVICE_ROLE_KEY");
const safeTarget = isSafeNexoIntegrationTestTarget({
  url: supabaseUrl, projectRef: Deno.env.get("NEXO_TEST_SUPABASE_PROJECT_REF"),
  allowMutations: Deno.env.get("NEXO_TEST_ALLOW_MUTATIONS"),
});
const enabled = Boolean(supabaseUrl && publishableKey && accountAEmail && accountAPassword &&
  accountBEmail && accountBPassword && expectedA && expectedB && safeTarget);
if ((supabaseUrl || publishableKey || accountAEmail || accountBEmail) && !enabled) {
  console.warn("Messenger poll/location integration test ignored: dedicated non-production credentials are incomplete.");
}

Deno.test({
  name: "Messenger poll/location authorization invariants",
  ignore: !enabled,
  fn: async () => {
    const a = await signIn(accountAEmail!, accountAPassword!, "Account A");
    const b = await signIn(accountBEmail!, accountBPassword!, "Account B");
    assert(a.userId === expectedA && b.userId === expectedB, "Test credentials do not match approved IDs.");
    assert(a.userId !== b.userId, "Test accounts must be distinct.");
    let groupId: string | null = null;
    let pollId: string | null = null;
    let locationId: string | null = null;
    try {
      groupId = await rpc<string>(a.client, "nexo_groups_create", {
        p_title: "NEXO Messenger security " + crypto.randomUUID().slice(0, 8),
        p_description: "Disposable authorization test group",
      });
      await rpc<string>(a.client, "nexo_groups_invite", { p_conversation_id: groupId, p_invited_user_id: b.userId });
      const invitations = await rpc<Array<{ invitation_id: string; conversation_id: string }>>(b.client, "nexo_groups_get_my_invitations");
      const invitation = invitations.find((item) => item.conversation_id === groupId);
      assert(invitation, "Group invitation was not delivered to test account B.");
      await rpc<boolean>(b.client, "nexo_groups_accept_invitation", { p_invitation_id: invitation.invitation_id });

      pollId = await rpc<string>(a.client, "nexo_messaging_create_poll", {
        p_conversation_id: groupId, p_question: "Authorization test?", p_options: ["Yes", "No"], p_allows_multiple: false,
      });

      // Make B a true non-member before the negative read/vote checks.
      await rpc<boolean>(a.client, "nexo_groups_remove_member", { p_conversation_id: groupId, p_member_id: b.userId });
      await expectRpcError(
        b.client,
        "nexo_messaging_get_poll",
        { p_message_id: pollId },
        "Non-member poll read"
      );
      await expectRpcError(
        b.client,
        "nexo_messaging_vote_poll",
        { p_message_id: pollId, p_option_id: crypto.randomUUID() },
        "Non-member poll vote"
      );

      // Restore membership for the positive authorization and remaining expiry/block tests.
      await rpc<string>(a.client, "nexo_groups_invite", { p_conversation_id: groupId, p_invited_user_id: b.userId });
      const reinvite = await rpc<Array<{ invitation_id: string; conversation_id: string }>>(b.client, "nexo_groups_get_my_invitations");
      const reinvitation = reinvite.find((item) => item.conversation_id === groupId);
      assert(reinvitation, "Group re-invitation was not delivered to test account B.");
      await rpc<boolean>(b.client, "nexo_groups_accept_invitation", { p_invitation_id: reinvitation.invitation_id });

      const visible = await rpc<Array<{ option_id: string }>>(b.client, "nexo_messaging_get_poll", { p_message_id: pollId });
      assert(visible.length === 2, "Active group member could not read the poll.");
      await rpc<boolean>(b.client, "nexo_messaging_vote_poll", { p_message_id: pollId, p_option_id: visible[0].option_id });

      const closePollId = await rpc<string>(a.client, "nexo_messaging_create_poll", {
        p_conversation_id: groupId, p_question: "Close authorization?", p_options: ["Keep", "Close"], p_allows_multiple: false,
      });
      await expectRpcError(
        b.client,
        "nexo_messaging_close_poll",
        { p_message_id: closePollId },
        "Non-creator member close"
      );
      await rpc<boolean>(a.client, "nexo_messaging_close_poll", { p_message_id: closePollId });

      const directId = await rpc<string>(a.client, "nexo_messaging_get_or_create_direct_conversation", {
        p_user_one: a.userId, p_user_two: b.userId,
      });
      await expectRpcError(a.client, "nexo_messaging_create_poll", {
        p_conversation_id: directId, p_question: "Direct poll", p_options: ["A", "B"], p_allows_multiple: false,
      }, "Direct-chat poll creation");

      await expectRpcError(a.client, "nexo_messaging_create_poll", {
        p_conversation_id: groupId, p_question: "One option", p_options: ["A"], p_allows_multiple: false,
      }, "Invalid one-option poll");
      await expectRpcError(a.client, "nexo_messaging_create_poll", {
        p_conversation_id: groupId, p_question: "Eleven options",
        p_options: Array.from({ length: 11 }, (_, i) => "Option " + i), p_allows_multiple: false,
      }, "Invalid eleven-option poll");
      await expectRpcError(a.client, "nexo_messaging_create_poll", {
        p_conversation_id: groupId, p_question: "Duplicate options",
        p_options: ["Same", "same"], p_allows_multiple: false,
      }, "Duplicate poll options");

      locationId = await rpc<string>(a.client, "nexo_messaging_send_location", {
        p_conversation_id: groupId, p_latitude: 23.8103, p_longitude: 90.4125, p_accuracy_meters: 15, p_ttl_seconds: 300,
      });
      const activeLocationRead = await b.client.rpc("nexo_messaging_get_location", { p_message_id: locationId });
      assert(!activeLocationRead.error && activeLocationRead.data?.message_id === locationId, "Active group member could not read the shared location.");

      await rpc<boolean>(a.client, "nexo_block_user", { p_blocked_user_id: b.userId });
      await expectRpcError(b.client, "nexo_messaging_vote_poll", { p_message_id: pollId, p_option_id: visible[0].option_id }, "Blocked-member vote");
      const blockedRead = await b.client.rpc("nexo_messaging_get_poll", { p_message_id: pollId });
      assert(Boolean(blockedRead.error) || !((blockedRead.data as unknown[]) ?? []).length, "Blocked member retained poll visibility.");
      await rpc<boolean>(a.client, "nexo_unblock_user", { p_blocked_user_id: b.userId });

      await rpc<boolean>(a.client, "nexo_groups_remove_member", { p_conversation_id: groupId, p_member_id: b.userId });
      const removedRead = await b.client.rpc("nexo_messaging_get_poll", { p_message_id: pollId });
      assert(Boolean(removedRead.error) || !((removedRead.data as unknown[]) ?? []).length, "Removed member retained poll visibility.");
      await expectRpcError(b.client, "nexo_messaging_vote_poll", { p_message_id: pollId, p_option_id: visible[0].option_id }, "Removed-member vote");

      const removedLocation = await b.client.rpc("nexo_messaging_get_location", { p_message_id: locationId });
      assert(Boolean(removedLocation.error) || !((removedLocation.data as unknown[]) ?? []).length, "Removed member read a location.");

      if (serviceRoleKey) {
        const admin = createClient(supabaseUrl!, serviceRoleKey, { auth: { persistSession: false, autoRefreshToken: false } });
        const expiredMessage = crypto.randomUUID();
        const expiredAt = new Date(Date.now() - 60_000).toISOString();
        const message = await admin.from("messages").insert({
          id: expiredMessage, conversation_id: groupId, sender_id: a.userId,
          message_type: "location", body: "Expired test location", expires_at: expiredAt,
        }).select("id").single();
        assert(!message.error, "Expired-location message fixture failed.");
        const row = await admin.from("message_locations").insert({
          message_id: expiredMessage, latitude: 23.8103, longitude: 90.4125,
          accuracy_meters: 10, expires_at: expiredAt, created_by: a.userId,
        });
        assert(!row.error, "Expired-location row fixture failed.");
        const expiredRead = await b.client.rpc("nexo_messaging_get_location", { p_message_id: expiredMessage });
        assert(Boolean(expiredRead.error) || !((expiredRead.data as unknown[]) ?? []).length, "Expired location bypassed authenticated authorization.");
        await admin.from("message_locations").delete().eq("message_id", expiredMessage);
        await admin.from("messages").delete().eq("id", expiredMessage);
      } else {
        console.log("Expired-location fixture SKIPPED: NEXO_MESSENGER_TEST_SERVICE_ROLE_KEY not configured.");
      }
    } finally {
      if (pollId) try { await rpc<boolean>(a.client, "nexo_messaging_delete_message", { p_message_id: pollId, p_delete_for: "everyone" }); } catch {}
      if (locationId) try { await rpc<boolean>(a.client, "nexo_messaging_delete_message", { p_message_id: locationId, p_delete_for: "everyone" }); } catch {}
      if (groupId) try { await rpc<boolean>(a.client, "nexo_groups_leave", { p_conversation_id: groupId }); } catch {}
      try { await a.client.auth.signOut(); } catch {}
      try { await b.client.auth.signOut(); } catch {}
    }
  },
});
