package org.telegram.ui.spark;

import android.content.Context;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.telegram.messenger.R;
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
            items.add(UItem.asButton(ID_BASE + i, t.name, t.preview(25)));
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
            only.setOnClickListener(v -> only.setChecked(!only.isChecked(), true));
            box.addView(only, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 0));
        } else {
            only = null;
        }

        AlertDialog.Builder b = new AlertDialog.Builder(ctx);
        b.setTitle(SparkUi.mark(existing == null ? "Neue Vorlage" : "Vorlage bearbeiten"));
        b.setView(box);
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
