package br.navegador;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.TextUtils;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebStorage;
import android.widget.EditText;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;


final class Controls {
    final MainActivity a;
    int current;
    final SharedPreferences prefs;
    final Shortcuts links;
    boolean ready;
    final ArrayList<String> tabs = new ArrayList<>();
    String waiting;

    Controls(MainActivity activity) {
        this.a = activity;
        this.prefs = this.a.getSharedPreferences("voz23", 0);
        this.tabs.add(MainActivity.HOME);
        this.links = new Shortcuts(a,prefs);
    }

    void loaded() {
        this.ready = true;
        this.a.prepareScript();
        if (this.waiting == null || this.a.isDestroyed()) {
            return;
        }
        String u = this.waiting;
        this.waiting = null;
        this.a.go(u);
    }

    boolean valid(String u) {
        if (u == null || u.length() > 8192) return false;
        Uri parsed=Uri.parse(u);
        return MainActivity.isWeb(parsed) && a.reason(parsed,true).isEmpty();
    }

    boolean saveable(String u) {
        return valid(u) && u.length()<2048 && !MainActivity.accountPage(Uri.parse(u))
            && !Rules.sensitive(Uri.decode(u));
    }

    void remember(String u) {
        if (this.a.privateMode || !this.prefs.getBoolean("history", false) || !saveable(u)) {
            return;
        }
        Uri uri = Uri.parse(u);
        add("recent", uri.buildUpon().clearQuery().fragment(null).build().toString(), 40);
    }

    void add(String k, String s, int limit) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        set.add(s);
        set.addAll(Arrays.asList(this.prefs.getString(k, "").split("\n")));
        set.remove("");
        ArrayList<String> list = new ArrayList<>(set);
        this.prefs.edit().putString(k, TextUtils.join("\n", list.subList(0, Math.min(limit, list.size())))).apply();
    }

    void list(final String key, String title) {
        String raw = this.prefs.getString(key, "");
        if (raw.isEmpty()) {
            this.a.toast("Lista vazia");
        } else {
            final String[] urls = raw.split("\n");
            new AlertDialog.Builder(this.a).setTitle(title).setItems(urls, new DialogInterface.OnClickListener() {
                @Override
                public final void onClick(DialogInterface dialogInterface, int i) {
                    Controls.this.siteOptions(urls, key, dialogInterface, i);
                }
            }).show();
        }
    }

    void siteOptions(final String[] urls, final String key, DialogInterface d, final int i) {
        final String u = urls[i];
        new AlertDialog.Builder(this.a).setTitle(Uri.parse(u).getHost()).setItems(new String[]{"Abrir", "Remover"}, new DialogInterface.OnClickListener() {
            @Override
            public final void onClick(DialogInterface dialogInterface, int i2) {
                Controls.this.removeSite(u, urls, i, key, dialogInterface, i2);
            }
        }).show();
    }

    void removeSite(String u, String[] urls, int i, String key, DialogInterface dlg, int n) {
        if (n != 0) {
            List<String> copy = new ArrayList<>(Arrays.asList(urls));
            copy.remove(i);
            this.prefs.edit().putString(key, TextUtils.join("\n", copy)).apply();
        } else if (valid(u)) {
            this.a.go(u);
        } else {
            this.a.toast("Destino bloqueado");
        }
    }

    void favorites(final boolean save) {
        final String u = this.a.web.getUrl();
        if (save && !saveable(u)) {
            this.a.toast("Abra uma página pública antes de salvar");
        } else {
            final String[] folders = {"Geral", "Vídeos", "Leitura"};
            new AlertDialog.Builder(this.a).setTitle(save ? "Salvar em" : "Favoritos").setItems(folders, new DialogInterface.OnClickListener() {
                @Override
                public final void onClick(DialogInterface dialogInterface, int i) {
                    Controls.this.folder(save, u, folders, dialogInterface, i);
                }
            }).show();
        }
    }

    void folder(boolean save, String u, String[] folders, DialogInterface d, int i) {
        if (save) {
            add("folder" + i, u, 60);
            this.a.toast("Salvo em " + folders[i]);
        } else {
            list("folder" + i, folders[i]);
        }
    }

    void shortcuts() { links.manage(); }
    void home() { links.render(); }

    void switchTabs() {
        String here = this.a.web.getUrl();
        this.tabs.set(this.current, saveable(here) ? here : MainActivity.HOME);
        final List<String> items = new ArrayList<>();
        int i = 0;
        while (i < this.tabs.size()) {
            items.add((i == this.current ? "● " : "") + (MainActivity.HOME.equals(this.tabs.get(i)) ? "Início" : this.tabs.get(i)));
            i++;
        }
        if (this.tabs.size() < 5) {
            items.add("Nova aba");
        }
        items.add("Fechar aba atual");
        new AlertDialog.Builder(this.a).setTitle("Abas • recarregar ao alternar").setItems((CharSequence[]) items.toArray(new String[0]), new DialogInterface.OnClickListener() {
            @Override
            public final void onClick(DialogInterface dialogInterface, int i2) {
                Controls.this.selectTab(items, dialogInterface, i2);
            }
        }).show();
    }

    void selectTab(List items, DialogInterface d, int i) {
        if (i == this.current) {
            return;
        }
        if (i == items.size() - 1) {
            this.tabs.remove(this.current);
            if (this.tabs.isEmpty()) {
                this.tabs.add(MainActivity.HOME);
            }
            this.current = Math.min(this.current, this.tabs.size() - 1);
        } else {
            if (i == this.tabs.size()) {
                this.tabs.add(MainActivity.HOME);
            }
            this.current = i;
        }
        this.a.clearAfterLoad = true;
        this.a.go(this.tabs.get(this.current));
    }

    void menu() {
        String[] items = {"Início", "Pesquisar ou digitar endereço", "Abas", "Favoritos", "Salvar favorito", "Editar atalhos", "Histórico", "Sessão privada", "Zoom do texto", "Velocidade do cursor", "Modo leitura", "Privacidade", "Armazenamento", "Ajuda de voz", "Downloads", "Diagnóstico", "Central de atualizações", "Navegação por foco ou cursor"};
        if (this.a.privateMode) {
            items = new String[]{"Início", "Pesquisar ou digitar endereço", "Encerrar sessão privada", "Zoom do texto", "Modo leitura"};
        }
        new AlertDialog.Builder(this.a).setTitle(this.a.privateMode ? "Privado" : "Ao Vivo").setItems(items, new DialogInterface.OnClickListener() {
            @Override
            public final void onClick(DialogInterface dialogInterface, int i) {
                Controls.this.selectMenu(dialogInterface, i);
            }
        }).show();
    }

    void selectMenu(DialogInterface d, int i) {
        if (this.a.privateMode && i == 2) {
            this.a.finish();
            return;
        }
        if (this.a.privateMode && i > 2) {
            i = i == 3 ? 8 : 10;
        }
        switch (i) {
            case 0:
                this.a.toHome();
                break;
            case 1:
                this.a.ask();
                break;
            case 2:
                switchTabs();
                break;
            case 3:
                favorites(false);
                break;
            case 4:
                favorites(true);
                break;
            case 5:
                shortcuts();
                break;
            case 6:
                history();
                break;
            case 7:
                this.a.startActivity(new Intent(this.a, (Class<?>) PrivateActivity.class));
                break;
            case 8:
            case 9:
                adjust(i == 8);
                break;
            case 10:
                reader();
                break;
            case 11:
                privacy();
                break;
            case 12:
                Espaco.dialog(this.a, this.a.web);
                break;
            case 14: a.downloads.manage(); break;
            case 15: a.diag.show(a); break;
            case 16: a.updates.check(true); break;
            case 17:
                boolean focus=!prefs.getBoolean("focus",false);
                prefs.edit().putBoolean("focus",focus).apply();
                a.cursor.setVisibility(focus||a.home()?8:0);
                a.web.requestFocus();
                a.toast(focus?"Foco nativo. Menu para voltar ao cursor.":"Cursor ativo");
                break;
            case 13:
                new AlertDialog.Builder(this.a).setTitle("Voz e controle remoto").setMessage("Teste “abrir YouTube”, “abrir favorito” seguido do domínio, “pesquisar futebol”, “pausar”, “avançar” ou “voltar dez segundos”. A Alexa e a busca dependem do Fire TV e do player. Em formulários, ative a navegação por foco no menu.").setPositiveButton("OK", (DialogInterface.OnClickListener) null).show();
                break;
        }
    }

    void history() {
        final boolean enabled = this.prefs.getBoolean("history", false);
        AlertDialog.Builder title = new AlertDialog.Builder(this.a).setTitle("Histórico local • até 40 endereços");
        String[] strArr = new String[3];
        strArr[0] = "Ver histórico";
        strArr[1] = enabled ? "Desativar registro" : "Ativar registro";
        strArr[2] = "Apagar histórico";
        title.setItems(strArr, new DialogInterface.OnClickListener() {
            @Override
            public final void onClick(DialogInterface dialogInterface, int i) {
                Controls.this.selectHistory(enabled, dialogInterface, i);
            }
        }).show();
    }

    void selectHistory(boolean enabled, DialogInterface d, int i) {
        if (i == 0) {
            list("recent", "Histórico");
        } else {
            if (i != 1) {
                this.prefs.edit().remove("recent").apply();
                this.a.web.clearHistory();
                this.a.toast("Histórico apagado");
                return;
            }
            this.prefs.edit().putBoolean("history", !enabled).apply();
        }
    }

    void privacy() {
        final boolean cookies = this.prefs.getBoolean("third", false);
        AlertDialog.Builder title = new AlertDialog.Builder(this.a).setTitle("Privacidade");
        String[] strArr = new String[2];
        strArr[0] = cookies ? "Bloquear cookies de terceiros" : "Permitir cookies de terceiros";
        strArr[1] = "Limpar cookies e dados de sites";
        title.setItems(strArr, new DialogInterface.OnClickListener() {
            @Override
            public final void onClick(DialogInterface dialogInterface, int i) {
                Controls.this.selectPrivacy(cookies, dialogInterface, i);
            }
        }).show();
    }

    void selectPrivacy(boolean cookies, DialogInterface d, int i) {
        if (i != 0) {
            new AlertDialog.Builder(this.a).setTitle("Encerrar sessões e apagar os dados dos sites?").setNegativeButton("Cancelar", (DialogInterface.OnClickListener) null).setPositiveButton("Apagar", new DialogInterface.OnClickListener() {
                @Override
                public final void onClick(DialogInterface dialogInterface, int i2) {
                    Controls.this.eraseData(dialogInterface, i2);
                }
            }).show();
            return;
        }
        this.prefs.edit().putBoolean("third", !cookies).apply();
        CookieManager.getInstance().setAcceptThirdPartyCookies(this.a.web, !cookies);
        this.a.toast("Recarregue a página para aplicar");
    }

    void eraseData(DialogInterface x, int n) {
        this.a.toHome();
        this.a.web.clearCache(true);
        this.a.clearAfterLoad=true;
        WebStorage.getInstance().deleteAllData();
        CookieManager.getInstance().removeAllCookies(new ValueCallback<Boolean>() {
            @Override
            public final void onReceiveValue(Boolean obj) {
                Controls.this.cookiesDone((Boolean) obj);
            }
        });
    }

    void cookiesDone(Boolean ok) {
        this.a.toast("Dados apagados");
    }

    void adjust(final boolean zoom) {
        String[] options = zoom ? new String[]{"80%", "100%", "125%", "150%", "180%"} : new String[]{"Lento", "Normal", "Rápido"};
        new AlertDialog.Builder(this.a).setTitle(zoom ? "Zoom do texto" : "Cursor").setItems(options, new DialogInterface.OnClickListener() {
            @Override
            public final void onClick(DialogInterface dialogInterface, int i) {
                Controls.this.selectSize(zoom, dialogInterface, i);
            }
        }).show();
    }

    void selectSize(boolean zoom, DialogInterface d, int i) {
        int value = zoom ? new int[]{80, 100, 125, 150, 180}[i] : new int[]{60, 100, 165}[i];
        if (zoom) {
            this.a.textZoom=value;
            if(!a.home()) this.a.web.getSettings().setTextZoom(value);
        }
        if (!this.a.privateMode) {
            this.prefs.edit().putInt(zoom ? "zoom" : "speed", value).apply();
        }
    }

    void reader() {
        if (this.a.home()) {
            return;
        }
        this.a.web.evaluateJavascript("(()=>{let e=document.querySelector('article,main,[role=main]')||document.body;return e?e.innerText.slice(0,45000):''})()", new ValueCallback<String>() {
            @Override
            public final void onReceiveValue(String obj) {
                Controls.this.showReader((String) obj);
            }
        });
    }

    void showReader(String raw) {
        if (this.a.isFinishing() || this.a.isDestroyed()) {
            return;
        }
        try {
            String body = new JSONArray("[" + raw + "]").getString(0);
            if (body.trim().isEmpty()) {
                this.a.toast("Nenhum texto disponível");
            } else {
                new AlertDialog.Builder(this.a).setTitle("Leitura").setMessage(body).setPositiveButton("Fechar", (DialogInterface.OnClickListener) null).show();
            }
        } catch (Exception e) {
            this.a.toast("Leitura indisponível");
        }
    }
}
