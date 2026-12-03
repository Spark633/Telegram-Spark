package org.telegram.ui.spark;

import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.spark.SparkConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;

/**
 * Nachrichtensuche ueber alle Chats mit Filtern: von wem (alle / ich / bestimmte Person)
 * und wo (alles / Gruppen / Privatchats / Kanaele).
 */
public class SparkMessageSearchActivity extends UniversalFragment {

    private static final int ID_QUERY = 1;
    private static final int ID_FROM = 2;
    private static final int ID_WHERE = 3;
    private static final int ID_SEARCH = 4;
    private static final int ID_MORE = 5;
    private static final int ID_BASE = 1000;

    private static final String[] WHERE_NAMES = {"Überall", "Gruppen", "Privatchats", "Kanäle"};
    private static final int FROM_ALL = 0, FROM_ME = 1, FROM_USER = 2;

    private String query = "";
    private int from = FROM_ALL;
    private TLRPC.User fromUser;
    private boolean running;
    private boolean canLoadMore;
    private String progress;
    private int token;

    private final ArrayList<TLRPC.Message> results = new ArrayList<>();
    private final HashSet<String> seen = new HashSet<>();

    // globale Suche: Fortsetzung
    private int nextRate;
    private TLRPC.InputPeer nextPeer;
    private int nextId;
    // Personensuche: Chats und je Chat die Fortsetzung
    private final ArrayList<Long> personPeers = new ArrayList<>();
    private final ArrayList<Integer> personOffsets = new ArrayList<>();   // -1 = fertig

    @Override
    protected CharSequence getTitle() {
        return "Nachrichtensuche";
    }

    @Override
    public void onFragmentDestroy() {
        token++;
        super.onFragmentDestroy();
    }

    private int where() {
        return SparkConfig.prefs().getInt("msgSearchWhere", 0);
    }

    private String fromLabel() {
        if (from == FROM_ME) return "Ich";
        if (from == FROM_USER && fromUser != null) return UserObject.getUserName(fromUser);
        return "Alle";
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asButton(ID_QUERY, R.drawable.msg_search, "Suchbegriff", query.isEmpty() ? "antippen" : query));
        items.add(UItem.asButton(ID_FROM, R.drawable.msg_contacts, "Von", fromLabel()));
        items.add(UItem.asButton(ID_WHERE, R.drawable.msg_groups, "Wo", WHERE_NAMES[where()]));
        items.add(UItem.asButton(ID_SEARCH, R.drawable.msg_search, running ? "Suche läuft …" : "Suchen").accent());
        if (running) {
            items.add(UItem.asShadow(progress != null ? progress : "Suche läuft …"));
        } else if (results.isEmpty()) {
            items.add(UItem.asShadow("Gesucht wird in allen Chats, in denen du gerade bist. Bei einer bestimmten Person durchsucht Sparkgram euren Privatchat und eure gemeinsamen Gruppen. Antippen eines Treffers springt zur Nachricht."));
        }
        if (!results.isEmpty() || !running && token > 0 && progress != null) {
            items.add(UItem.asHeader(results.size() + " Treffer"));
        }
        SimpleDateFormat f = new SimpleDateFormat("dd.MM.yy HH:mm", Locale.GERMANY);
        for (int i = 0; i < results.size(); i++) {
            TLRPC.Message m = results.get(i);
            long did = MessageObject.getDialogId(m);
            String chat = SparkNotesActivity.dialogName(currentAccount, did);
            String sender = senderName(m, did);
            String title = sender != null ? chat + " · " + sender : chat;
            items.add(UItem.asButton(ID_BASE + i, title, f.format(new Date(m.date * 1000L))));
            items.add(UItem.asShadow(snippet(m)));
        }
        if (canLoadMore && !running) {
            items.add(UItem.asButton(ID_MORE, R.drawable.msg_download, "Mehr laden").accent());
        }
    }

    private String senderName(TLRPC.Message m, long did) {
        long fromId = MessageObject.getFromChatId(m);
        if (m.out || fromId == getUserConfig().getClientUserId()) return "Ich";
        if (fromId == did || fromId == 0) return null;
        if (fromId > 0) {
            TLRPC.User u = getMessagesController().getUser(fromId);
            return u != null ? UserObject.getUserName(u) : null;
        }
        TLRPC.Chat c = getMessagesController().getChat(-fromId);
        return c != null ? c.title : null;
    }

    /** Textausschnitt um den Suchbegriff, Begriff fett. */
    private CharSequence snippet(TLRPC.Message m) {
        String text = m.message;
        if (TextUtils.isEmpty(text)) return m.media != null && !(m.media instanceof TLRPC.TL_messageMediaEmpty) ? "[Medien]" : "";
        String flat = text.replace('\n', ' ');
        String low = flat.toLowerCase(Locale.ROOT);
        String q = query.toLowerCase(Locale.ROOT);
        int pos = q.isEmpty() ? -1 : low.indexOf(q);
        int start = pos < 0 ? 0 : Math.max(0, pos - 50);
        int end = Math.min(flat.length(), start + 160);
        String prefix = start > 0 ? "… " : "";
        SpannableStringBuilder sb = new SpannableStringBuilder(prefix + flat.substring(start, end) + (end < flat.length() ? " …" : ""));
        if (!q.isEmpty()) {
            String part = sb.toString().toLowerCase(Locale.ROOT);
            int p = part.indexOf(q);
            while (p >= 0) {
                sb.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), p, p + q.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                p = part.indexOf(q, p + q.length());
            }
        }
        return sb;
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_QUERY) {
            editQuery();
        } else if (item.id == ID_FROM) {
            chooseFrom();
        } else if (item.id == ID_WHERE) {
            String[] names = WHERE_NAMES.clone();
            names[where()] = names[where()] + "  ✓";
            AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
            b.setTitle(SparkUi.mark("Wo suchen?"));
            b.setItems(names, (d, w) -> {
                SparkConfig.prefs().edit().putInt("msgSearchWhere", w).apply();
                listView.adapter.update(true);
            });
            showDialog(b.create());
        } else if (item.id == ID_SEARCH) {
            if (running) return;
            if (query.trim().isEmpty() && from != FROM_USER) {
                editQuery();
                return;
            }
            startSearch();
        } else if (item.id == ID_MORE) {
            if (running) return;
            running = true;
            listView.adapter.update(true);
            if (from == FROM_USER) nextPerson(token, 0, results.size() + 30);
            else nextGlobal(token, results.size() + 30, 0);
        } else {
            int i = item.id - ID_BASE;
            if (i < 0 || i >= results.size()) return;
            TLRPC.Message m = results.get(i);
            long did = MessageObject.getDialogId(m);
            Bundle args = new Bundle();
            if (DialogObject.isUserDialog(did)) args.putLong("user_id", did);
            else args.putLong("chat_id", -did);
            args.putInt("message_id", m.id);
            presentFragment(new ChatActivity(args));
        }
    }

    /** Lange druecken: Text der Nachricht kopieren. */
    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        int i = item.id - ID_BASE;
        if (i < 0 || i >= results.size()) return false;
        String text = results.get(i).message;
        if (TextUtils.isEmpty(text)) return false;
        AndroidUtilities.addToClipboard(text);
        org.telegram.ui.Components.BulletinFactory.of(this).createCopyBulletin("Text kopiert").show();
        return true;
    }

    private EditText input(String text, String hint) {
        final EditText edit = new EditText(getParentActivity());
        edit.setSingleLine(true);
        edit.setText(text);
        edit.setSelection(edit.length());
        edit.setHint(hint);
        edit.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        edit.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        return edit;
    }

    private void showInput(String title, String message, EditText edit, String ok, Runnable onOk) {
        FrameLayout box = new FrameLayout(getParentActivity());
        box.addView(edit, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 24, 0, 24, 0));
        AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
        b.setTitle(SparkUi.mark(title));
        if (message != null) b.setMessage(message);
        b.setView(box);
        b.setPositiveButton(ok, (d, w) -> onOk.run());
        b.setNegativeButton("Abbrechen", null);
        showDialog(b.create());
        AndroidUtilities.runOnUIThread(() -> {
            edit.requestFocus();
            AndroidUtilities.showKeyboard(edit);
        }, 200);
    }

    private void editQuery() {
        final EditText edit = input(query, "z. B. fave");
        showInput("Suchbegriff", null, edit, "Suchen", () -> {
            query = edit.getText().toString().trim();
            listView.adapter.update(true);
            if (!query.isEmpty() || from == FROM_USER) startSearch();
        });
    }

    private void chooseFrom() {
        String[] opts = {"Alle" + (from == FROM_ALL ? "  ✓" : ""), "Ich" + (from == FROM_ME ? "  ✓" : ""),
            "Person …" + (from == FROM_USER && fromUser != null ? "  ✓ " + UserObject.getUserName(fromUser) : "")};
        AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
        b.setTitle(SparkUi.mark("Nachrichten von"));
        b.setItems(opts, (d, w) -> {
            if (w == 2) {
                pickPerson();
            } else {
                from = w;
                listView.adapter.update(true);
            }
        });
        showDialog(b.create());
    }

    /** Person ueber Namen oder @Benutzernamen waehlen (aus Kontakten und Chats). */
    private void pickPerson() {
        final EditText edit = input("", "Name oder @Benutzername");
        showInput("Person wählen", null, edit, "Suchen", () -> {
            String q = edit.getText().toString().trim();
            if (q.isEmpty()) return;
            ArrayList<TLRPC.User> matches = findUsers(q);
            if (matches.isEmpty()) {
                resolveUsername(q.startsWith("@") ? q.substring(1) : q);
            } else if (matches.size() == 1) {
                setPerson(matches.get(0));
            } else {
                String[] names = new String[matches.size()];
                for (int i = 0; i < matches.size(); i++) {
                    TLRPC.User u = matches.get(i);
                    String un = UserObject.getPublicUsername(u);
                    names[i] = UserObject.getUserName(u) + (un != null ? "  @" + un : "");
                }
                AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
                b.setTitle(SparkUi.mark("Welche Person?"));
                b.setItems(names, (d, w) -> setPerson(matches.get(w)));
                showDialog(b.create());
            }
        });
    }

    private void setPerson(TLRPC.User u) {
        fromUser = u;
        from = FROM_USER;
        listView.adapter.update(true);
    }

    private ArrayList<TLRPC.User> findUsers(String q) {
        String low = q.toLowerCase(Locale.ROOT);
        String uname = low.startsWith("@") ? low.substring(1) : null;
        ArrayList<TLRPC.User> res = new ArrayList<>();
        HashSet<Long> ids = new HashSet<>();
        ArrayList<Long> candidates = new ArrayList<>();
        for (TLRPC.Dialog d : getMessagesController().getAllDialogs()) if (DialogObject.isUserDialog(d.id)) candidates.add(d.id);
        for (TLRPC.TL_contact c : getContactsController().contacts) candidates.add(c.user_id);
        for (long id : candidates) {
            if (ids.contains(id) || res.size() >= 30) continue;
            TLRPC.User u = getMessagesController().getUser(id);
            if (u == null || UserObject.isDeleted(u)) continue;
            String un = UserObject.getPublicUsername(u);
            boolean hit;
            if (uname != null) hit = un != null && un.toLowerCase(Locale.ROOT).equals(uname);
            else hit = UserObject.getUserName(u).toLowerCase(Locale.ROOT).contains(low) || un != null && un.toLowerCase(Locale.ROOT).contains(low);
            if (hit) {
                ids.add(id);
                res.add(u);
            }
        }
        return res;
    }

    private void resolveUsername(String username) {
        TLRPC.TL_contacts_resolveUsername req = new TLRPC.TL_contacts_resolveUsername();
        req.username = username;
        getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (res instanceof TLRPC.TL_contacts_resolvedPeer) {
                TLRPC.TL_contacts_resolvedPeer r = (TLRPC.TL_contacts_resolvedPeer) res;
                getMessagesController().putUsers(r.users, false);
                getMessagesController().putChats(r.chats, false);
                if (!r.users.isEmpty()) {
                    setPerson(r.users.get(0));
                    return;
                }
            }
            org.telegram.ui.Components.BulletinFactory.of(this).createErrorBulletin("Keine Person „" + username + "“ gefunden.").show();
        }));
    }

    // ---------------------------------------------------------------- Suche

    private void startSearch() {
        final int my = ++token;
        running = true;
        canLoadMore = false;
        results.clear();
        seen.clear();
        nextRate = 0;
        nextPeer = new TLRPC.TL_inputPeerEmpty();
        nextId = 0;
        progress = "Suche …";
        listView.adapter.update(true);
        if (from == FROM_USER && fromUser != null) {
            loadPersonPeers(my);
        } else {
            nextGlobal(my, 30, 0);
        }
    }

    private void finish(int my) {
        if (my != token) return;
        running = false;
        if (listView != null) listView.adapter.update(true);
    }

    private boolean add(TLRPC.Message m) {
        if (m == null || m instanceof TLRPC.TL_messageEmpty || m instanceof TLRPC.TL_messageService) return false;
        long did = MessageObject.getDialogId(m);
        if (!seen.add(did + "_" + m.id)) return false;
        if (from == FROM_ME && !(m.out || MessageObject.getFromChatId(m) == getUserConfig().getClientUserId())) return false;
        if (!matchesWhere(did)) return false;
        results.add(m);
        return true;
    }

    private boolean matchesWhere(long did) {
        int w = where();
        if (w == 0) return true;
        if (DialogObject.isUserDialog(did)) return w == 2;
        TLRPC.Chat c = getMessagesController().getChat(-did);
        boolean channel = c != null && ChatObject.isChannel(c) && !c.megagroup;
        return w == 3 ? channel : w == 1 && !channel;
    }

    /** Globale Suche seitenweise, bis genug Treffer da sind (bei „Ich“ wird gefiltert). */
    private void nextGlobal(int my, int want, int pages) {
        if (my != token) return;
        TLRPC.TL_messages_searchGlobal req = new TLRPC.TL_messages_searchGlobal();
        req.q = query;
        req.filter = new TLRPC.TL_inputMessagesFilterEmpty();
        req.offset_rate = nextRate;
        req.offset_peer = nextPeer != null ? nextPeer : new TLRPC.TL_inputPeerEmpty();
        req.offset_id = nextId;
        req.limit = 50;
        int w = where();
        req.groups_only = w == 1;
        req.users_only = w == 2;
        req.broadcasts_only = w == 3;
        getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (my != token) return;
            if (!(res instanceof TLRPC.messages_Messages)) {
                progress = err != null ? "Fehler: " + err.text : null;
                canLoadMore = false;
                finish(my);
                return;
            }
            TLRPC.messages_Messages m = (TLRPC.messages_Messages) res;
            getMessagesController().putUsers(m.users, false);
            getMessagesController().putChats(m.chats, false);
            for (TLRPC.Message msg : m.messages) add(msg);
            boolean more = !m.messages.isEmpty() && m.messages.size() >= 20;
            if (more) {
                TLRPC.Message last = m.messages.get(m.messages.size() - 1);
                nextRate = m.next_rate != 0 ? m.next_rate : last.date;
                nextPeer = getMessagesController().getInputPeer(MessageObject.getDialogId(last));
                nextId = last.id;
            }
            canLoadMore = more;
            progress = "Suche … " + results.size() + " Treffer";
            if (more && results.size() < want && pages < 8) {
                if (listView != null) listView.adapter.update(true);
                AndroidUtilities.runOnUIThread(() -> nextGlobal(my, want, pages + 1), 300);
            } else {
                finish(my);
            }
        }));
    }

    /** Privatchat und gemeinsame Gruppen der Person bestimmen. */
    private void loadPersonPeers(int my) {
        personPeers.clear();
        personOffsets.clear();
        int w = where();
        if (w == 3) {
            progress = "In Kanälen gibt es keine einzelnen Absender – wähle „Überall“, „Gruppen“ oder „Privatchats“.";
            finish(my);
            return;
        }
        if (w == 0 || w == 2) {
            personPeers.add(fromUser.id);
            personOffsets.add(0);
        }
        if (w == 2) {
            nextPerson(my, 0, 30);
            return;
        }
        progress = "Gemeinsame Gruppen laden …";
        listView.adapter.update(true);
        TLRPC.TL_messages_getCommonChats req = new TLRPC.TL_messages_getCommonChats();
        req.user_id = getMessagesController().getInputUser(fromUser);
        req.max_id = 0;
        req.limit = 100;
        getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (my != token) return;
            if (res instanceof TLRPC.messages_Chats) {
                ArrayList<TLRPC.Chat> chats = ((TLRPC.messages_Chats) res).chats;
                getMessagesController().putChats(chats, false);
                for (TLRPC.Chat c : chats) {
                    if (ChatObject.isChannel(c) && !c.megagroup) continue;
                    if (ChatObject.isNotInChat(c)) continue;
                    personPeers.add(-c.id);
                    personOffsets.add(0);
                }
            }
            nextPerson(my, 0, 30);
        }));
    }

    /** Die Chats der Person nacheinander nach ihren Nachrichten durchsuchen. */
    private void nextPerson(int my, int index, int want) {
        if (my != token) return;
        if (index >= personPeers.size()) {
            Collections.sort(results, (a, b) -> b.date - a.date);
            canLoadMore = false;
            for (int o : personOffsets) if (o >= 0) canLoadMore = true;
            finish(my);
            return;
        }
        int offset = personOffsets.get(index);
        if (offset < 0) {
            nextPerson(my, index + 1, want);
            return;
        }
        long did = personPeers.get(index);
        progress = "Suche in " + SparkNotesActivity.dialogName(currentAccount, did) + " … (" + (index + 1) + "/" + personPeers.size() + ") · " + results.size() + " Treffer";
        if (listView != null) listView.adapter.update(true);
        TLRPC.TL_messages_search req = new TLRPC.TL_messages_search();
        req.peer = getMessagesController().getInputPeer(did);
        req.q = query;
        req.from_id = getMessagesController().getInputPeer(fromUser.id);
        req.flags |= 1;
        req.filter = new TLRPC.TL_inputMessagesFilterEmpty();
        req.offset_id = offset;
        req.limit = 30;
        getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (my != token) return;
            if (res instanceof TLRPC.messages_Messages) {
                TLRPC.messages_Messages m = (TLRPC.messages_Messages) res;
                getMessagesController().putUsers(m.users, false);
                getMessagesController().putChats(m.chats, false);
                for (TLRPC.Message msg : m.messages) add(msg);
                if (m.messages.size() >= 30) personOffsets.set(index, m.messages.get(m.messages.size() - 1).id);
                else personOffsets.set(index, -1);
            } else {
                personOffsets.set(index, -1);
            }
            AndroidUtilities.runOnUIThread(() -> nextPerson(my, index + 1, want), err != null ? 1200 : 250);
        }));
    }
}
