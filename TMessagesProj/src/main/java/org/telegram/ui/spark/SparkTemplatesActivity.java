package org.telegram.ui.spark;

import android.content.Context;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.messenger.spark.SparkTemplates;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.CheckBoxCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** Textvorlagen verwalten: antippen = bearbeiten, lange druecken = loeschen. */
public class SparkTemplatesActivity extends UniversalFragment {

    private static final int ID_ADD = 1;
    private static final int ID_BASE = 1000;

    @Override
    protected CharSequence getTitle() {
        return "Textvorlagen";
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        ArrayList<SparkTemplates.Item> list = SparkTemplates.list();
        items.add(UItem.asButton(ID_ADD, R.drawable.msg_add, "Neue Vorlage").accent());
        boolean header = false;
        for (int i = 0; i < list.size(); i++) {
            SparkTemplates.Item t = list.get(i);
            if (!t.isGlobal()) continue;
            if (!header) {
                items.add(UItem.asHeader("Für alle Chats"));
                header = true;
            }
            if (t.users.isEmpty()) {
                items.add(UItem.asButton(ID_BASE + i, t.name, t.preview(25)));
            } else {
                ArrayList<String> n = new ArrayList<>();
                for (long u : t.users) n.add(accountLabel(u));
                items.add(UItem.asButton(ID_BASE + i, t.name, "nur " + TextUtils.join(", ", n)));
            }
        }
        header = false;
        for (int i = 0; i < list.size(); i++) {
            SparkTemplates.Item t = list.get(i);
            if (t.isGlobal()) continue;
            if (!header) {
                items.add(UItem.asHeader("Nur für einen Chat"));
                header = true;
            }
            items.add(UItem.asButton(ID_BASE + i, t.name, SparkNotesActivity.dialogName(t.account, t.dialogId)));
        }
        items.add(UItem.asShadow("Im Chat: ⋮ → ✦ Sparkgram → Notiz & Medien → Textvorlagen. Dort kannst du auch den Text im Eingabefeld als Vorlage speichern – mit Formatierung. Antippen = bearbeiten, lange drücken = löschen."));
    }

    /** Name eines angemeldeten Kontos zur Nutzer-ID. */
    static String accountLabel(long uid) {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            UserConfig uc = UserConfig.getInstance(a);
            if (uc.isClientActivated() && uc.getClientUserId() == uid) {
                TLRPC.User u = uc.getCurrentUser();
                return u != null ? UserObject.getUserName(u) : "Konto " + (a + 1);
            }
        }
        return "abgemeldetes Konto";
    }

    private static EditText field(Context ctx, String hint) {
        EditText e = new EditText(ctx);
        e.setHint(hint);
        e.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        e.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        return e;
    }

    /**
     * Eingabedialog fuer eine Vorlage.
     * @param index      -1 = neu
     * @param dialogId   Chat, aus dem heraus gespeichert wird (0 = keiner; dann nur bei bestehenden Chat-Vorlagen waehlbar)
     * @param prefill    vorbelegter (formatierter) Text, z. B. aus dem Eingabefeld
     */
    public static void edit(BaseFragment fragment, int index, int account, long dialogId, CharSequence prefill, Runnable done) {
        Context ctx = fragment.getParentActivity();
        if (ctx == null) return;
        ArrayList<SparkTemplates.Item> list = SparkTemplates.list();
        final SparkTemplates.Item existing = index >= 0 && index < list.size() ? list.get(index) : null;

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        final EditText name = field(ctx, "Name, z. B. Lieblingsessen");
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        final EditText text = field(ctx, "Text der Vorlage");
        text.setMinLines(3);
        text.setMaxLines(10);
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        if (existing != null) {
            name.setText(existing.name);
            text.setText(SparkTemplates.toSpannable(existing, text.getPaint().getFontMetricsInt()));
        } else if (prefill != null) {
            text.setText(prefill);
        }
        box.addView(name, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24, 0, 24, 0));
        box.addView(text, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24, 8, 24, 0));

        // Gueltigkeit: nur dieser Chat / alle Chats
        final long scopeDialog = existing != null && !existing.isGlobal() ? existing.dialogId : dialogId;
        final int scopeAccount = existing != null && !existing.isGlobal() ? existing.account : account;
        final CheckBoxCell only;
        if (scopeDialog != 0) {
            only = new CheckBoxCell(ctx, 1);
            only.setBackground(Theme.getSelectorDrawable(false));
            String chatName = SparkNotesActivity.dialogName(scopeAccount, scopeDialog);
            boolean checked = existing != null ? !existing.isGlobal() : false;
            only.setText("Nur in „" + chatName + "“", "", checked, false);
            box.addView(only, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 0));
        } else {
            only = null;
        }

        // Konten (nur bei „alle Chats“ und mehreren angemeldeten Konten)
        final ArrayList<Long> accUsers = new ArrayList<>();
        final ArrayList<CheckBoxCell> accChecks = new ArrayList<>();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()) accUsers.add(UserConfig.getInstance(a).getClientUserId());
        }
        final LinearLayout accBox = new LinearLayout(ctx);
        accBox.setOrientation(LinearLayout.VERTICAL);
        if (accUsers.size() > 1) {
            TextView head = new TextView(ctx);
            head.setText("Gilt für Konten:");
            head.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader));
            head.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 14);
            accBox.addView(head, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24, 8, 24, 0));
            for (int k = 0; k < accUsers.size(); k++) {
                long uid = accUsers.get(k);
                CheckBoxCell c = new CheckBoxCell(ctx, 1);
                c.setBackground(Theme.getSelectorDrawable(false));
                boolean on = existing == null || existing.users.isEmpty() || existing.users.contains(uid);
                c.setText(accountLabel(uid), "", on, false);
                c.setOnClickListener(v -> c.setChecked(!c.isChecked(), true));
                accChecks.add(c);
                accBox.addView(c, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            }
            box.addView(accBox, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }
        if (only != null) {
            accBox.setVisibility(only.isChecked() ? View.GONE : View.VISIBLE);
            only.setOnClickListener(v -> {
                only.setChecked(!only.isChecked(), true);
                accBox.setVisibility(only.isChecked() ? View.GONE : View.VISIBLE);
            });
        }

        AlertDialog.Builder b = new AlertDialog.Builder(ctx);
        b.setTitle(SparkUi.mark(existing == null ? "Neue Vorlage" : "Vorlage bearbeiten"));
        android.widget.ScrollView scroll = new android.widget.ScrollView(ctx);
        scroll.addView(box);
        b.setView(scroll);
        b.setPositiveButton("Speichern", (d, w) -> {
            CharSequence content = text.getText();
            if (content == null || content.toString().trim().isEmpty()) return;
            ArrayList<SparkTemplates.Item> l = SparkTemplates.list();
            SparkTemplates.Item it = existing != null && index < l.size() ? l.get(index) : new SparkTemplates.Item();
            SparkTemplates.setContent(it, scopeAccount, content);
            String n = name.getText().toString().trim();
            it.name = TextUtils.isEmpty(n) ? SparkTemplates.defaultName(it.text) : n;
            if (only != null && only.isChecked()) {
                it.account = scopeAccount;
                it.dialogId = scopeDialog;
            } else {
                it.account = 0;
                it.dialogId = 0;
            }
            it.users.clear();
            if (it.dialogId == 0 && !accChecks.isEmpty()) {
                ArrayList<Long> sel = new ArrayList<>();
                for (int k = 0; k < accChecks.size(); k++) if (accChecks.get(k).isChecked()) sel.add(accUsers.get(k));
                // alle oder keins ausgewaehlt = alle Konten (auch spaeter hinzugefuegte)
                if (!sel.isEmpty() && sel.size() < accUsers.size()) it.users.addAll(sel);
            }
            if (existing == null || index >= l.size()) l.add(it);
            SparkTemplates.save(l);
            if (done != null) done.run();
        });
        b.setNegativeButton("Abbrechen", null);
        fragment.showDialog(b.create());
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_ADD) {
            edit(this, -1, currentAccount, 0, null, () -> listView.adapter.update(true));
        } else if (item.id >= ID_BASE) {
            edit(this, item.id - ID_BASE, currentAccount, 0, null, () -> listView.adapter.update(true));
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id < ID_BASE) return false;
        final int i = item.id - ID_BASE;
        ArrayList<SparkTemplates.Item> cur = SparkTemplates.list();
        if (i >= cur.size()) return false;
        AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
        b.setTitle("Vorlage „" + cur.get(i).name + "“ löschen?");
        b.setPositiveButton("Löschen", (d, w) -> {
            ArrayList<SparkTemplates.Item> l = SparkTemplates.list();
            if (i < l.size()) l.remove(i);
            SparkTemplates.save(l);
            listView.adapter.update(true);
        });
        b.setNegativeButton("Abbrechen", null);
        showDialog(b.create());
        return true;
    }
}
