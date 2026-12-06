package org.telegram.ui.spark;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.spark.SparkConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;

/**
 * Gruppensuche mit Tags: sucht jeden Tag einzeln und in Kombinationen ueber Telegrams globale Suche,
 * optional zusaetzlich als #Hashtag in oeffentlichen Kanaelen, laedt die Beschreibungen und sortiert nach Treffern
 * in Name, Benutzername und Beschreibung.
 */
public class SparkGroupSearchActivity extends UniversalFragment {

    private static final int ID_QUERY = 1;
    private static final int ID_HASHTAGS = 2;
    private static final int ID_TYPE = 3;
    private static final int ID_MIN = 4;
    private static final int ID_SEARCH = 5;
    private static final int ID_NOT_JOINED = 6;
    private static final int ID_MIN_TAGS = 7;
    private static final int TAGS_ALL = 99;
    private static final int ID_BASE = 1000;

    private static final String[] TYPE_NAMES = {"Gruppen und Kanäle", "nur Gruppen", "nur Kanäle"};
    private static final int[] MIN_VALUES = {0, 50, 500, 5000};

    private static class Result {
        TLRPC.Chat chat;
        String about;
        int members;
        int score;          // Anzahl getroffener Tags
        int hashtagHits;    // gefunden ueber #Hashtag
        String snippet;
        boolean aboutLoaded;
    }

    private String query = "";
    private boolean running;
    private String progress;
    private int token;
    private final LinkedHashMap<Long, Result> found = new LinkedHashMap<>();
    private final ArrayList<Result> shown = new ArrayList<>();

    @Override
    protected CharSequence getTitle() {
        return "Gruppensuche";
    }

    @Override
    public void onFragmentDestroy() {
        token++;
        super.onFragmentDestroy();
    }

    private boolean hashtags() {
        return SparkConfig.prefs().getBoolean("groupSearchHashtags", true);
    }

    private int type() {
        return SparkConfig.prefs().getInt("groupSearchType", 0);
    }

    private boolean notJoined() {
        return SparkConfig.prefs().getBoolean("groupSearchNotJoined", false);
    }

    /** Mindestens passende Tags (1 … 4 oder TAGS_ALL). */
    private int minTagsSetting() {
        return SparkConfig.prefs().getInt("groupSearchMinTags", 1);
    }

    private int minTags() {
        int n = Math.max(1, words().size());
        return Math.min(minTagsSetting(), n);
    }

    private int minMembers() {
        return SparkConfig.prefs().getInt("groupSearchMin", 0);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asButton(ID_QUERY, R.drawable.msg_search, "Tags", query.isEmpty() ? "antippen" : query));
        items.add(UItem.asCheck(ID_HASHTAGS, "Auch #Hashtags in Kanalbeiträgen suchen").setChecked(hashtags()));
        items.add(UItem.asButton(ID_TYPE, R.drawable.msg_groups, "Anzeigen", TYPE_NAMES[type()]));
        items.add(UItem.asButton(ID_MIN, R.drawable.msg_contacts, "Mindestens Mitglieder", String.valueOf(minMembers())));
        items.add(UItem.asButton(ID_MIN_TAGS, R.drawable.msg_filled_general, "Mindestens passende Tags", minTagsSetting() == TAGS_ALL ? "alle" : String.valueOf(minTagsSetting())));
        items.add(UItem.asCheck(ID_NOT_JOINED, "Nur Gruppen, in denen ich nicht bin").setChecked(notJoined()));
        items.add(UItem.asButton(ID_SEARCH, R.drawable.msg_search, running ? "Suche läuft …" : "Suchen").accent());
        if (running) {
            items.add(UItem.asShadow(progress != null ? progress : "Suche läuft …"));
        } else {
            items.add(UItem.asShadow("Jeder Tag wird einzeln und kombiniert gesucht. Treffer sind danach gruppiert, wie viele deiner Tags im Namen, @Namen oder in der Beschreibung vorkommen. Telegram findet nur Gruppen, deren Name oder @Name einen Tag enthält – oder die per #Hashtag auftauchen."));
        }

        shown.clear();
        int t = type(), min = minMembers();
        boolean onlyNew = notJoined();
        for (Result r : found.values()) {
            if (onlyNew && !ChatObject.isNotInChat(getMessagesController().getChat(r.chat.id) != null ? getMessagesController().getChat(r.chat.id) : r.chat)) continue;
            boolean channel = ChatObject.isChannel(r.chat) && !r.chat.megagroup;
            if (t == 1 && channel || t == 2 && !channel) continue;
            if (r.members < min) continue;
            if (r.score < minTags()) continue;
            shown.add(r);
        }
        Collections.sort(shown, (a, b) -> a.score != b.score ? b.score - a.score : b.members - a.members);
        if (!found.isEmpty() && shown.isEmpty()) {
            items.add(UItem.asHeader("0 Treffer"));
        }
        int words = words().size();
        int lastScore = -1;
        for (int i = 0; i < shown.size() && i < 200; i++) {
            Result r = shown.get(i);
            if (r.score != lastScore) {
                lastScore = r.score;
                int count = 0;
                for (Result o : shown) if (o.score == r.score) count++;
                String head = r.score >= words ? (words == 1 ? "Tag passt" : "Alle " + words + " Tags") : r.score + " von " + words + " Tags";
                items.add(UItem.asHeader(head + " (" + count + ")"));
            }
            boolean channel = ChatObject.isChannel(r.chat) && !r.chat.megagroup;
            items.add(UItem.asButton(ID_BASE + i, r.chat.title, String.format(Locale.GERMANY, "%,d 👥", r.members)));
            String kind = (channel ? "📢 Kanal" : "👥 Gruppe") + " · " + r.score + "/" + words + " Tags" + (r.hashtagHits > 0 ? " · #" : "");
            android.text.SpannableStringBuilder line = new android.text.SpannableStringBuilder(kind);
            line.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, kind.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (!TextUtils.isEmpty(r.snippet)) line.append(" · ").append(r.snippet);
            items.add(UItem.asShadow(line));
        }
    }

    private ArrayList<String> words() {
        ArrayList<String> w = new ArrayList<>();
        for (String s : query.toLowerCase(Locale.ROOT).split("[\\s,;]+")) {
            s = s.replace("#", "").trim();
            if (s.length() >= 2 && !w.contains(s)) w.add(s);
            if (w.size() >= 5) break;
        }
        return w;
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_QUERY) {
            editQuery();
        } else if (item.id == ID_HASHTAGS) {
            SparkConfig.prefs().edit().putBoolean("groupSearchHashtags", !hashtags()).apply();
            listView.adapter.update(true);
        } else if (item.id == ID_MIN_TAGS) {
            int cur = minTagsSetting();
            int next = cur == TAGS_ALL ? 1 : cur + 1;
            if (next > 4 || next >= Math.max(2, words().size())) next = cur == TAGS_ALL ? 1 : TAGS_ALL;
            SparkConfig.prefs().edit().putInt("groupSearchMinTags", next).apply();
            listView.adapter.update(true);
            if (!running && !found.isEmpty() && next != 1) {
                // fehlende Beschreibungen nachladen, damit keine Gruppe zu Unrecht wegfaellt
                running = true;
                loadAbouts(token);
            }
        } else if (item.id == ID_NOT_JOINED) {
            SparkConfig.prefs().edit().putBoolean("groupSearchNotJoined", !notJoined()).apply();
            listView.adapter.update(true);
        } else if (item.id == ID_TYPE) {
            SparkConfig.prefs().edit().putInt("groupSearchType", (type() + 1) % TYPE_NAMES.length).apply();
            listView.adapter.update(true);
        } else if (item.id == ID_MIN) {
            int idx = 0;
            for (int i = 0; i < MIN_VALUES.length; i++) if (MIN_VALUES[i] == minMembers()) idx = i;
            SparkConfig.prefs().edit().putInt("groupSearchMin", MIN_VALUES[(idx + 1) % MIN_VALUES.length]).apply();
            listView.adapter.update(true);
        } else if (item.id == ID_SEARCH) {
            if (running) return;
            if (words().isEmpty()) {
                editQuery();
                return;
            }
            startSearch();
        } else {
            int i = item.id - ID_BASE;
            if (i < 0 || i >= shown.size()) return;
            TLRPC.Chat c = shown.get(i).chat;
            getMessagesController().putChat(c, false);
            Bundle args = new Bundle();
            args.putLong("chat_id", c.id);
            presentFragment(new ChatActivity(args));
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        int i = item.id - ID_BASE;
        if (i < 0 || i >= shown.size()) return false;
        Result r = shown.get(i);
        String un = ChatObject.getPublicUsername(r.chat);
        AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
        b.setTitle(r.chat.title);
        b.setMessage((un != null ? "@" + un + "\n" : "") + r.members + " Mitglieder\n\n" + (TextUtils.isEmpty(r.about) ? "(keine Beschreibung)" : r.about));
        if (un != null) {
            b.setNeutralButton("Link kopieren", (d, w) -> {
                AndroidUtilities.addToClipboard("https://t.me/" + un);
                BulletinFactory.of(this).createCopyLinkBulletin().show();
            });
        }
        b.setPositiveButton("OK", null);
        showDialog(b.create());
        return true;
    }

    private void editQuery() {
        final EditText edit = new EditText(getParentActivity());
        edit.setSingleLine(true);
        edit.setText(query);
        edit.setSelection(edit.length());
        edit.setHint("z. B. furry art commission");
        edit.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        edit.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        FrameLayout box = new FrameLayout(getParentActivity());
        box.addView(edit, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 24, 0, 24, 0));
        AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
        b.setTitle(SparkUi.mark("Tags"));
        b.setMessage("Bis zu 5 Tags, mit Leerzeichen getrennt.");
        b.setView(box);
        b.setPositiveButton("Suchen", (d, w) -> {
            query = edit.getText().toString().trim();
            listView.adapter.update(true);
            if (!words().isEmpty()) startSearch();
        });
        b.setNegativeButton("Abbrechen", null);
        showDialog(b.create());
        AndroidUtilities.runOnUIThread(() -> {
            edit.requestFocus();
            AndroidUtilities.showKeyboard(edit);
        }, 200);
    }

    // ---------------------------------------------------------------- Suche

    private void startSearch() {
        final int my = ++token;
        running = true;
        found.clear();
        ArrayList<String> w = words();
        // Suchbegriffe: jedes Wort, Paare, alles zusammen
        LinkedHashSet<String> qs = new LinkedHashSet<>();
        qs.add(TextUtils.join(" ", w));
        qs.addAll(w);
        for (int i = 0; i < w.size(); i++) for (int j = i + 1; j < w.size(); j++) qs.add(w.get(i) + " " + w.get(j));
        final ArrayList<String> queries = new ArrayList<>(qs);
        while (queries.size() > 14) queries.remove(queries.size() - 1);
        final ArrayList<String> tags = hashtags() ? w : new ArrayList<>();
        progress = "Suche … 0/" + (queries.size() + tags.size());
        listView.adapter.update(true);
        nextQuery(my, queries, tags, 0);
    }

    private void nextQuery(int my, ArrayList<String> queries, ArrayList<String> tags, int index) {
        if (my != token) return;
        int total = queries.size() + tags.size();
        if (index >= total) {
            loadAbouts(my);
            return;
        }
        progress = "Suche … " + index + "/" + total + " · " + found.size() + " gefunden";
        if (listView != null) listView.adapter.update(true);
        if (index < queries.size()) {
            TLRPC.TL_contacts_search req = new TLRPC.TL_contacts_search();
            req.q = queries.get(index);
            req.limit = 50;
            getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
                if (res instanceof TLRPC.TL_contacts_found) {
                    TLRPC.TL_contacts_found f = (TLRPC.TL_contacts_found) res;
                    getMessagesController().putChats(f.chats, false);
                    for (TLRPC.Chat c : f.chats) addChat(c, false);
                }
                AndroidUtilities.runOnUIThread(() -> nextQuery(my, queries, tags, index + 1), err != null ? 1500 : 400);
            }));
        } else {
            TLRPC.TL_channels_searchPosts req = new TLRPC.TL_channels_searchPosts();
            req.flags |= 1;
            req.hashtag = tags.get(index - queries.size());
            req.offset_peer = new TLRPC.TL_inputPeerEmpty();
            req.limit = 50;
            getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
                if (res instanceof TLRPC.messages_Messages) {
                    TLRPC.messages_Messages m = (TLRPC.messages_Messages) res;
                    getMessagesController().putChats(m.chats, false);
                    for (TLRPC.Chat c : m.chats) addChat(c, true);
                }
                AndroidUtilities.runOnUIThread(() -> nextQuery(my, queries, tags, index + 1), err != null ? 1500 : 400);
            }));
        }
    }

    private void addChat(TLRPC.Chat c, boolean viaHashtag) {
        if (c == null || c instanceof TLRPC.TL_channelForbidden || c instanceof TLRPC.TL_chatForbidden) return;
        if (!ChatObject.isChannel(c) && !(c instanceof TLRPC.TL_chat)) return;
        Result r = found.get(c.id);
        if (r == null) {
            r = new Result();
            r.chat = c;
            r.members = c.participants_count;
            found.put(c.id, r);
        }
        if (viaHashtag) r.hashtagHits++;
        r.score = score(r);
    }

    private int score(Result r) {
        String hay = ((r.chat.title != null ? r.chat.title : "") + " " + (ChatObject.getPublicUsername(r.chat) != null ? ChatObject.getPublicUsername(r.chat) : "")
            + " " + (r.about != null ? r.about : "")).toLowerCase(Locale.ROOT);
        int s = 0;
        for (String w : words()) if (hay.contains(w)) s++;
        return s;
    }

    /** Beschreibungen der besten Treffer laden (mit Pausen), dann neu sortieren. */
    private void loadAbouts(int my) {
        ArrayList<Result> list = new ArrayList<>(found.values());
        Collections.sort(list, (a, b) -> a.score != b.score ? b.score - a.score : b.members - a.members);
        final ArrayList<Result> todo = new ArrayList<>();
        int need = minTags();
        int top = 0;
        for (Result r : list) {
            if (!ChatObject.isChannel(r.chat) || r.aboutLoaded) continue;
            if (top < 30) {
                todo.add(r);
                top++;
            } else if (need > 1 && r.score < need && todo.size() < 80) {
                // bei strengerem Filter: auch weiter unten Beschreibungen laden
                todo.add(r);
            }
        }
        nextAbout(my, todo, 0);
    }

    private void nextAbout(int my, ArrayList<Result> todo, int index) {
        if (my != token) return;
        if (index >= todo.size()) {
            running = false;
            if (listView != null) listView.adapter.update(true);
            return;
        }
        progress = "Beschreibungen laden … " + index + "/" + todo.size();
        if (listView != null) listView.adapter.update(true);
        Result r = todo.get(index);
        TLRPC.TL_channels_getFullChannel req = new TLRPC.TL_channels_getFullChannel();
        req.channel = MessagesController.getInputChannel(r.chat);
        getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (res instanceof TLRPC.TL_messages_chatFull) {
                TLRPC.TL_messages_chatFull f = (TLRPC.TL_messages_chatFull) res;
                if (f.full_chat != null) {
                    r.aboutLoaded = true;
                    r.about = f.full_chat.about;
                    if (f.full_chat.participants_count > 0) r.members = f.full_chat.participants_count;
                    r.score = score(r);
                    r.snippet = snippet(r.about);
                }
            }
            AndroidUtilities.runOnUIThread(() -> nextAbout(my, todo, index + 1), err != null ? 1500 : 300);
        }));
    }

    /** Stelle der Beschreibung mit dem ersten Tag (ca. 120 Zeichen). */
    private String snippet(String about) {
        if (TextUtils.isEmpty(about)) return null;
        String low = about.toLowerCase(Locale.ROOT);
        int pos = -1;
        for (String w : words()) {
            int p = low.indexOf(w);
            if (p >= 0 && (pos < 0 || p < pos)) pos = p;
        }
        String flat = about.replace('\n', ' ');
        if (pos < 0) return flat.length() > 120 ? flat.substring(0, 120) + " …" : flat;
        int start = Math.max(0, pos - 40);
        int end = Math.min(flat.length(), start + 120);
        return (start > 0 ? "… " : "") + flat.substring(start, end) + (end < flat.length() ? " …" : "");
    }
}
