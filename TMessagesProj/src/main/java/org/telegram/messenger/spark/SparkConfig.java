package org.telegram.messenger.spark;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/**
 * Zentrale Schalter fuer alle Sparkgram-Zusatzfunktionen.
 * Jede Funktion ist einzeln aktivierbar und wird PRO KONTO gespeichert ("sparkgram_config_<konto>").
 * App-weite Werte (Updates, "Was ist neu", Pruefabstaende) liegen weiter in "sparkgram_config".
 */
public class SparkConfig {

    // Hauptschalter: aus = alle Zusatzfunktionen aus, Einzeleinstellungen bleiben erhalten
    public static final String MASTER = "master";
    // Updates: auch Testversionen (Branch entwicklung) anbieten
    public static final String UPDATE_TEST_BUILDS = "updateTestBuilds";

    // Profil-Werkzeuge im Profilmenue, jeweils einzeln schaltbar
    public static final String PROFILE_COPY_ID = "profileCopyId";
    public static final String PROFILE_INFO = "profileInfo";
    // Kurze Info-Zeile direkt im Profil / in den Gruppen-Infos
    public static final String PROFILE_INFO_ROW = "profileInfoRow";
    // Datum/Uhrzeit beim Ansehen von Profilbildern
    public static final String PHOTO_DATE = "photoDate";
    public static final String PROFILE_CLONE = "profileClone";
    // Mehrere eigene Profilbilder auf einmal loeschen
    public static final String PHOTO_MANAGER = "photoManager";
    // Sparkgram-Funktionen auch im Drei-Punkte-Menue eines Chats
    public static final String CHAT_MENU = "chatMenu";
    // Eintraege unter einem Knopf "Sparkgram" sammeln statt einzeln (je Menue)
    public static final String PROFILE_MENU_GROUPED = "profileMenuGrouped";
    public static final String CHAT_MENU_GROUPED = "chatMenuGrouped";
    // Gruppen: pruefen, ob Absender noch Mitglied sind (Markierung am Namen)
    public static final String MEMBER_CHECK = "memberCheck";
    // Hinweis im Chat, wenn ein aktiver Gespraechsteilnehmer die Gruppe verlaesst
    public static final String MEMBER_CHECK_HINT = "memberCheckHint";
    // Geloeschte Nachrichten im Chat behalten und markieren
    public static final String KEEP_DELETED = "keepDeleted";
    // Auch selbst geloeschte Nachrichten lokal behalten
    public static final String KEEP_OWN_DELETED = "keepOwnDeleted";
    // Bearbeitungsverlauf speichern
    public static final String EDIT_HISTORY = "editHistory";
    // Nach einem Update einmal "Was ist neu?" anzeigen
    public static final String WHATS_NEW_HINT = "whatsNewHint";
    // Oberflaeche aufraeumen
    public static final String HIDE_PREMIUM = "hidePremium";
    public static final String HIDE_STARS = "hideStars";
    public static final String HIDE_BUSINESS = "hideBusiness";
    public static final String HIDE_WALLET = "hideWallet";
    // Nachrichten-Werkzeuge
    public static final String MSG_DETAILS = "msgDetails";
    public static final String MSG_REPEAT = "msgRepeat";
    public static final String FORWARD_TIME = "forwardTime";
    public static final String JUMP_FIRST = "jumpFirst";
    public static final String DELETE_OWN_ALL = "deleteOwnAll";
    // Rueckfrage vor dem Senden
    public static final String CONFIRM_STICKER = "confirmSticker";
    public static final String CONFIRM_GIF = "confirmGif";
    public static final String CONFIRM_VOICE = "confirmVoice";
    public static final String CONFIRM_REPEAT = "confirmRepeat";
    // Verlauf frueherer Benutzernamen/Namen
    public static final String NAME_HISTORY = "nameHistory";
    // Premium-Ausblenden automatisch aus, sobald ein Konto Premium hat
    public static final String HIDE_PREMIUM_AUTO = "hidePremiumAuto";
    // Lokale Spitznamen, Zeitzonen, Weiterleiten ohne Absender
    public static final String LOCAL_NAMES = "localNames";
    public static final String TIMEZONES = "timezones";
    public static final String FORWARD_NO_SENDER = "forwardNoSender";
    public static final String FORWARD_COUNT = "forwardCount";
    // Gruppen-Listen
    public static final String GROUP_ADMINS = "groupAdmins";
    public static final String GROUP_ACTIVE = "groupActive";
    public static final String CHANNEL_AUTHORS = "channelAuthors";
    // Uebersetzen: Chat-Uebersetzung ohne Premium (Google/DeepL)
    public static final String TRANSLATE_FREE = "translateFree";
    // eigene Nachricht vor dem Senden uebersetzen (Chat-Menue)
    public static final String TRANSLATE_OWN = "translateOwn";
    // Online-Protokoll (Status-Wechsel aufzeichnen)
    public static final String ONLINE_LOG = "onlineLog";
    // geloeschte Konten: zuletzt bekannten Namen zeigen
    public static final String DELETED_NAMES = "deletedNames";
    // mehr als 100 Nachrichten markieren (Weiterleiten/Loeschen in 100er-Paketen)
    public static final String SELECT_NO_LIMIT = "selectNoLimit";
    // Bereich markieren: lange druecken waehrend der Auswahl markiert alles dazwischen
    public static final String SELECT_RANGE = "selectRange";
    // Etappe 6: Medien
    public static final String QR_GALLERY = "qrGallery";
    public static final String STICKER_TOOLS = "stickerTools";
    public static final String COLLECTION = "collection";
    public static final String VOICE_TOOLS = "voiceTools";
    // Senden ueber eigenen Bot
    public static final String BOT_SEND = "botSend";
    // Etappe 7: Organisation
    public static final String MUTE_PEOPLE = "mutePeople";
    public static final String TEMPLATES = "templates";
    // Nachrichten stummgeschalteter Personen im Chat ausblenden
    public static final String MUTE_HIDE = "muteHide";
    // Lesezeichen mit Schlagwoertern, Nachrichten einer Person
    public static final String BOOKMARKS = "bookmarks";
    public static final String USER_MESSAGES = "userMessages";
    // Download-Knopf in der Chatuebersicht immer anzeigen
    public static final String ALWAYS_DOWNLOADS = "alwaysDownloads";
    // Etappe 7/8: lokal anheften, geloeschte Chats, Zwischenablage-Schutz
    public static final String LOCAL_PINS = "localPins";
    public static final String DELETED_CHATS = "deletedChats";
    public static final String CLIPBOARD_CLEAR = "clipboardClear";
    // verlassene/entfernte Gruppen in der Chatliste behalten (rot markiert)
    public static final String KEEP_LEFT_CHATS = "keepLeftChats";
    public static final String LEFT_FOLDER = "leftFolder";
    public static final String AUTO_FOLDERS = "autoFolders";
    public static final String PERSONA = "persona";
    public static final String ADMIN_TOOLS = "adminTools";
    public static final String LEFT_ONLY_FOLDER = "leftOnlyFolder";
    public static final String KICK_NOTIFY = "kickNotify";
    public static final String LEAVE_BACKUP = "leaveBackup";
    public static final String JOIN_REQUESTS = "joinRequests";
    public static final String JOIN_NOTIFY = "joinNotify";
    public static final String HIDE_GIFT_BUTTON = "hideGiftButton";
    public static final String CURRENCY_MENU = "currencyMenu";
    public static final String CURRENCY_AUTO = "currencyAuto";
    public static final String GROUP_SEARCH = "groupSearch";
    public static final String MSG_SEARCH = "msgSearch";
    public static final String PIN_HIGHLIGHT = "pinHighlight";
    // Sortierung: ungelesene Chats oben
    public static final String UNREAD_FIRST = "unreadFirst";

    // Doppeltipp auf eine Nachricht: 0 = Telegram (Reaktion), 1 = Antworten, 2 = Kopieren, 3 = Wiederholen, 4 = Lesezeichen
    public static final String[] DOUBLE_TAP_NAMES = {"Reaktion (Telegram)", "Antworten", "Kopieren", "Wiederholen", "Lesezeichen"};

    public static int doubleTap() {
        return get(MASTER) ? prefs().getInt("doubleTap", 0) : 0;
    }

    public static void setDoubleTap(int action) {
        prefs().edit().putInt("doubleTap", action).apply();
    }
    // Etappe 8: Ghost-Modus (Oberschalter + einzelne Teile)
    public static final String GHOST = "ghost";
    public static final String GHOST_READ = "ghostRead";
    public static final String GHOST_TYPING = "ghostTyping";
    public static final String GHOST_OFFLINE = "ghostOffline";
    // Chat als HTML exportieren
    public static final String EXPORT = "export";

    public static boolean ghost(String part) {
        return get(GHOST) && get(part);
    }

    public static int selectLimit() {
        return get(MASTER) ? 1000 : 100;
    }
    // Schlagwort-Alarm
    public static final String KEYWORDS = "keywords";
    // Kleine Markierung an allen Sparkgram-Funktionen
    public static final String SPARK_MARKER = "sparkMarker";
    // Private Notizen zu Personen, Gruppen und Kanaelen
    public static final String NOTES = "notes";
    // Beim Klonen uebernehmen
    public static final String CLONE_NAME = "cloneName";
    public static final String CLONE_BIO = "cloneBio";
    public static final String CLONE_PHOTO = "clonePhoto";

    private static SharedPreferences prefs;

    /** App-weite Einstellungen (fuer alle Konten gleich). */
    public static SharedPreferences prefs() {
        if (prefs == null) {
            prefs = ApplicationLoader.applicationContext.getSharedPreferences("sparkgram_config", Context.MODE_PRIVATE);
        }
        return prefs;
    }

    private static final SharedPreferences[] accountPrefs = new SharedPreferences[org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT];

    /** Einstellungen des aktuell gewaehlten Kontos. Beim ersten Zugriff werden die bisherigen (gemeinsamen) Werte uebernommen. */
    public static SharedPreferences accountPrefs() {
        int account = org.telegram.messenger.UserConfig.selectedAccount;
        if (account < 0 || account >= accountPrefs.length) {
            account = 0;
        }
        SharedPreferences p = accountPrefs[account];
        if (p == null) {
            p = ApplicationLoader.applicationContext.getSharedPreferences("sparkgram_config_" + account, Context.MODE_PRIVATE);
            if (!p.getBoolean("__migrated", false)) {
                SharedPreferences.Editor e = p.edit();
                for (java.util.Map.Entry<String, ?> en : prefs().getAll().entrySet()) {
                    if (en.getValue() instanceof Boolean && !isGlobal(en.getKey())) {
                        e.putBoolean(en.getKey(), (Boolean) en.getValue());
                    }
                }
                e.putBoolean("__migrated", true).apply();
            }
            accountPrefs[account] = p;
        }
        return p;
    }

    /** Werte, die fuer die ganze App gelten statt pro Konto. */
    private static boolean isGlobal(String key) {
        return UPDATE_TEST_BUILDS.equals(key) || WHATS_NEW_HINT.equals(key);
    }

    private static SharedPreferences store(String key) {
        return isGlobal(key) ? prefs() : accountPrefs();
    }

    /** Wert einer Funktion unter Beruecksichtigung des Hauptschalters. */
    public static boolean get(String key) {
        if (!MASTER.equals(key) && !UPDATE_TEST_BUILDS.equals(key) && !getRaw(MASTER)) {
            return false;
        }
        // feste Vorgaben ohne eigenen Schalter
        if (KEEP_OWN_DELETED.equals(key)) return getRaw(KEEP_DELETED);
        if (PHOTO_MANAGER.equals(key) || SELECT_NO_LIMIT.equals(key)) return true;
        return getRaw(key);
    }

    /** Premium ausblenden – entfaellt automatisch, wenn DIESES Konto Premium hat (falls so eingestellt). */
    public static boolean hidePremium() {
        if (!get(HIDE_PREMIUM)) {
            return false;
        }
        if (get(HIDE_PREMIUM_AUTO)) {
            try {
                if (org.telegram.messenger.UserConfig.getInstance(org.telegram.messenger.UserConfig.selectedAccount).isPremium()) {
                    return false;
                }
            } catch (Throwable ignore) {
            }
        }
        return true;
    }

    /** Gespeicherter Wert ohne Hauptschalter (fuer die Anzeige in den Einstellungen). */
    public static boolean getRaw(String key) {
        return store(key).getBoolean(key, defaultValue(key));
    }

    public static void set(String key, boolean value) {
        store(key).edit().putBoolean(key, value).apply();
    }

    public static boolean toggle(String key) {
        boolean value = !getRaw(key);
        set(key, value);
        return value;
    }

    private static boolean defaultValue(String key) {
        switch (key) {
            case MASTER:
            case NOTES:
            case PROFILE_COPY_ID:
            case PROFILE_INFO:
            case PROFILE_INFO_ROW:
            case PHOTO_DATE:
            case PROFILE_CLONE:
            case PHOTO_MANAGER:
            case SPARK_MARKER:
            case CHAT_MENU:
            case HIDE_PREMIUM_AUTO:
            case FORWARD_COUNT:
            case GROUP_ADMINS:
            case GROUP_ACTIVE:
            case CHANNEL_AUTHORS:
            case KEYWORDS:
            case TRANSLATE_FREE:
            case TRANSLATE_OWN:
            case ONLINE_LOG:
            case DELETED_NAMES:
            case SELECT_NO_LIMIT:
            case SELECT_RANGE:
            case QR_GALLERY:
            case STICKER_TOOLS:
            case COLLECTION:
            case VOICE_TOOLS:
            case BOT_SEND:
            case MUTE_PEOPLE:
            case FORWARD_NO_SENDER:
            case BOOKMARKS:
            case USER_MESSAGES:
            case ALWAYS_DOWNLOADS:
            case LOCAL_PINS:
            case DELETED_CHATS:
            case KEEP_LEFT_CHATS:
            case LEFT_FOLDER:
            case AUTO_FOLDERS:
            case PERSONA:
            case ADMIN_TOOLS:
            case KICK_NOTIFY:
            case JOIN_REQUESTS:
            case JOIN_NOTIFY:
            case HIDE_GIFT_BUTTON:
            case CURRENCY_MENU:
            case GROUP_SEARCH:
            case MSG_SEARCH:
            case PIN_HIGHLIGHT:
            case TEMPLATES:
            case GHOST_READ:
            case GHOST_TYPING:
            case GHOST_OFFLINE:
            case EXPORT:
            case LOCAL_NAMES:
            case TIMEZONES:
            case NAME_HISTORY:
            case MSG_DETAILS:
            case MSG_REPEAT:
            case FORWARD_TIME:
            case JUMP_FIRST:
            case DELETE_OWN_ALL:
            case WHATS_NEW_HINT:
            case KEEP_DELETED:
            case KEEP_OWN_DELETED:
            case EDIT_HISTORY:
            case MEMBER_CHECK:
            case MEMBER_CHECK_HINT:
            case CLONE_NAME:
            case CLONE_BIO:
            case CLONE_PHOTO:
                return true;
            case UPDATE_TEST_BUILDS:
                return !"main".equals(org.telegram.messenger.BuildConfig.SPARK_CHANNEL);
            default:
                return false;
        }
    }
}
