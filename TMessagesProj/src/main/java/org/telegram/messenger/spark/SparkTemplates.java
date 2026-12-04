package org.telegram.messenger.spark;

import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MediaDataController;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.QuoteSpan;
import org.telegram.ui.Components.TextStyleSpan;
import org.telegram.ui.Components.URLSpanReplacement;

import java.util.ArrayList;

/**
 * Textvorlagen mit Namen und Formatierung. Gelten fuer alle Chats (dialogId 0)
 * oder nur fuer einen Chat eines Kontos.
 */
public class SparkTemplates {

    public static class Item {
        public String name;
        public String text;
        public JSONArray entities;   // Formatierung (fett, kursiv, Spoiler …)
        public int account;
        public long dialogId;        // 0 = alle Chats
        public ArrayList<Long> users = new ArrayList<>(); // Konten (Nutzer-IDs) fuer „alle Chats“; leer = alle Konten

        public boolean isGlobal() {
            return dialogId == 0;
        }

        public boolean visibleIn(int acc, long dialog) {
            if (dialogId != 0) return account == acc && dialogId == dialog;
            return users.isEmpty() || users.contains(org.telegram.messenger.UserConfig.getInstance(acc).getClientUserId());
        }

        public String preview(int max) {
            String t = text == null ? "" : text.replace('\n', ' ').trim();
            return t.length() > max ? t.substring(0, max) + " …" : t;
        }
    }

    public static ArrayList<Item> list() {
        ArrayList<Item> list = new ArrayList<>();
        try {
            String raw = SparkConfig.prefs().getString("templates2", null);
            if (raw == null) {
                // alte Vorlagen (nur Text) uebernehmen
                JSONArray old = new JSONArray(SparkConfig.prefs().getString("templates", "[]"));
                for (int i = 0; i < old.length(); i++) {
                    Item it = new Item();
                    it.text = old.getString(i);
                    it.name = defaultName(it.text);
                    list.add(it);
                }
                save(list);
                return list;
            }
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Item it = new Item();
                it.name = o.optString("n");
                it.text = o.optString("t");
                it.entities = o.optJSONArray("e");
                it.account = o.optInt("a");
                it.dialogId = o.optLong("d");
                JSONArray us = o.optJSONArray("us");
                if (us != null) for (int k = 0; k < us.length(); k++) it.users.add(us.optLong(k));
                if (TextUtils.isEmpty(it.name)) it.name = defaultName(it.text);
                list.add(it);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return list;
    }

    public static void save(ArrayList<Item> list) {
        JSONArray a = new JSONArray();
        try {
            for (Item it : list) {
                JSONObject o = new JSONObject();
                o.put("n", it.name == null ? "" : it.name);
                o.put("t", it.text == null ? "" : it.text);
                if (it.entities != null && it.entities.length() > 0) o.put("e", it.entities);
                if (it.dialogId != 0) {
                    o.put("a", it.account);
                    o.put("d", it.dialogId);
                } else if (!it.users.isEmpty()) {
                    JSONArray us = new JSONArray();
                    for (long u : it.users) us.put(u);
                    o.put("us", us);
                }
                a.put(o);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        SparkConfig.prefs().edit().putString("templates2", a.toString()).apply();
    }

    /** Vorlagen fuer einen Chat: zuerst die dieses Chats, dann die fuer alle Chats. Liefert Indizes in list(). */
    public static ArrayList<Integer> indicesFor(ArrayList<Item> list, int account, long dialogId) {
        ArrayList<Integer> res = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) if (!list.get(i).isGlobal() && list.get(i).visibleIn(account, dialogId)) res.add(i);
        for (int i = 0; i < list.size(); i++) if (list.get(i).isGlobal() && list.get(i).visibleIn(account, dialogId)) res.add(i);
        return res;
    }

    public static String defaultName(String text) {
        if (text == null) return "Vorlage";
        String t = text.trim();
        int nl = t.indexOf('\n');
        if (nl > 0) t = t.substring(0, nl).trim();
        if (t.length() > 30) t = t.substring(0, 30).trim() + " …";
        return t.isEmpty() ? "Vorlage" : t;
    }

    /** Text und Formatierung aus einem (formatierten) Text uebernehmen. */
    public static void setContent(Item it, int account, CharSequence source) {
        CharSequence[] msg = new CharSequence[]{source == null ? "" : source};
        ArrayList<TLRPC.MessageEntity> ents = null;
        try {
            ents = MediaDataController.getInstance(account).getEntities(msg, true, false);
        } catch (Throwable e) {
            FileLog.e(e);
        }
        it.text = msg[0] == null ? "" : msg[0].toString();
        it.entities = toJson(ents);
    }

    private static JSONArray toJson(ArrayList<TLRPC.MessageEntity> ents) {
        JSONArray a = new JSONArray();
        if (ents == null) return a;
        try {
            for (TLRPC.MessageEntity e : ents) {
                String type = null;
                if (e instanceof TLRPC.TL_messageEntityBold) type = "b";
                else if (e instanceof TLRPC.TL_messageEntityItalic) type = "i";
                else if (e instanceof TLRPC.TL_messageEntityUnderline) type = "u";
                else if (e instanceof TLRPC.TL_messageEntityStrike) type = "s";
                else if (e instanceof TLRPC.TL_messageEntityCode || e instanceof TLRPC.TL_messageEntityPre) type = "m";
                else if (e instanceof TLRPC.TL_messageEntitySpoiler) type = "sp";
                else if (e instanceof TLRPC.TL_messageEntityTextUrl) type = "url";
                else if (e instanceof TLRPC.TL_messageEntityBlockquote) type = e.collapsed ? "qc" : "q";
                else if (e instanceof TLRPC.TL_messageEntityCustomEmoji) type = "ce";
                if (type == null) continue;
                JSONObject o = new JSONObject();
                o.put("y", type);
                o.put("o", e.offset);
                o.put("l", e.length);
                if (e.url != null && "url".equals(type)) o.put("u", e.url);
                if ("ce".equals(type)) o.put("id", ((TLRPC.TL_messageEntityCustomEmoji) e).document_id);
                a.put(o);
            }
        } catch (Exception ex) {
            FileLog.e(ex);
        }
        return a;
    }

    /** Vorlage als formatierten Text (fuer das Eingabefeld). */
    public static CharSequence toSpannable(Item it, Paint.FontMetricsInt fontMetrics) {
        SpannableStringBuilder sb = new SpannableStringBuilder(it.text == null ? "" : it.text);
        if (it.entities == null) return sb;
        int len = sb.length();
        for (int i = 0; i < it.entities.length(); i++) {
            try {
                JSONObject o = it.entities.getJSONObject(i);
                int start = o.optInt("o");
                int end = start + o.optInt("l");
                if (start < 0 || end > len || start >= end) continue;
                String y = o.optString("y");
                int flag = 0;
                switch (y) {
                    case "b": flag = TextStyleSpan.FLAG_STYLE_BOLD; break;
                    case "i": flag = TextStyleSpan.FLAG_STYLE_ITALIC; break;
                    case "u": flag = TextStyleSpan.FLAG_STYLE_UNDERLINE; break;
                    case "s": flag = TextStyleSpan.FLAG_STYLE_STRIKE; break;
                    case "m": flag = TextStyleSpan.FLAG_STYLE_MONO; break;
                    case "sp": flag = TextStyleSpan.FLAG_STYLE_SPOILER; break;
                    case "url":
                        sb.setSpan(new URLSpanReplacement(o.optString("u")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        break;
                    case "q":
                    case "qc":
                        QuoteSpan.putQuoteToEditable(sb, start, end, "qc".equals(y));
                        break;
                    case "ce":
                        sb.setSpan(new AnimatedEmojiSpan(o.optLong("id"), fontMetrics), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        break;
                }
                if (flag != 0) {
                    TextStyleSpan.TextStyleRun run = new TextStyleSpan.TextStyleRun();
                    run.flags |= flag;
                    MediaDataController.addStyleToText(new TextStyleSpan(run), start, end, sb, true);
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
        return sb;
    }
}
