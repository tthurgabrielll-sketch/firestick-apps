"""Patch the reviewed, pinned SmartTube voice search paths for Amazon Android Fire TV."""
from pathlib import Path

def patch_voice(target):
    target=Path(target)
    def replace(path,old,new):
        p=target/path
        s=p.read_text()
        if s.count(old)!=1:
            raise RuntimeError(f"Fire TV voice patch mismatch in {p}: {old[:65]}")
        p.write_text(s.replace(old,new))
    base=Path("smarttubetv/src/main/java/com/liskovsoft/smartyoutubetv2/tv/ui")
    frag=base/"mod/leanback/search/SearchSupportFragment.java"
    tags=base/"search/tags/SearchTagsFragment.java"
    tagsbase=base/"search/tags/vineyard/SearchTagsFragmentBase.java"
    bar=Path("leanback-1.0.0/src/main/java/androidx/leanback/widget/SearchBar.java")
    replace(frag, "    public void focusOnSearchField() {",
        """    protected boolean isFireTvDevice() {
        android.content.Context c = getContext();
        return c != null && ("Amazon".equalsIgnoreCase(android.os.Build.MANUFACTURER)
                || c.getPackageManager().hasSystemFeature("amazon.hardware.fire_tv"));
    }

    protected boolean hasNativeVoiceRecognizer() {
        try {
            return getContext() != null && SpeechRecognizer.isRecognitionAvailable(getContext());
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Do not pretend that the remote microphone is exposed on all Fire OS versions. */
    protected void fireTvKeyboardFallback(String message) {
        if (mSearchBar == null || mSearchTextEditor == null) return;
        mSearchBar.post(() -> {
            if (!isAdded() || mSearchBar == null || mSearchTextEditor == null) return;
            mSearchBar.stopRecognition();
            mSearchTextEditor.requestFocus();
            Helpers.showKeyboardAlt(mSearchTextEditor.getContext(), mSearchTextEditor);
            android.widget.Toast.makeText(mSearchTextEditor.getContext(), message,
                    android.widget.Toast.LENGTH_LONG).show();
        });
    }

    public void focusOnSearchField() {""")
    replace(frag, "        if (mSpeechRecognitionCallback == null && null == mSpeechRecognizer) {\n            mSpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(\n                    getContext());\n            mSearchBar.setSpeechRecognizer(mSpeechRecognizer);\n        }",
        """        if (mSpeechRecognitionCallback == null && null == mSpeechRecognizer) {
            if (isFireTvDevice() && !hasNativeVoiceRecognizer()) {
                setSpeechRecognitionCallback(() -> fireTvKeyboardFallback(
                        "O Fire OS não oferece reconhecimento de voz ao app. Use o teclado ou um microfone compatível."));
            } else {
                try {
                    mSpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(getContext());
                    mSearchBar.setSpeechRecognizer(mSpeechRecognizer);
                } catch (RuntimeException e) {
                    if (isFireTvDevice()) setSpeechRecognitionCallback(() -> fireTvKeyboardFallback(
                            "Reconhecimento de voz indisponível. Use o teclado."));
                    else Log.e(TAG, "Cannot initialize speech recognition", e);
                }
            }
        }""")
    replace(frag,"                MessageHelpers.showMessage(getContext(), com.liskovsoft.smartyoutubetv2.common.R.string.not_supported_by_device);",
        """                if (isFireTvDevice()) {
                    fireTvKeyboardFallback("Microfone não autorizado. Verifique Permissões do aplicativo no Fire OS.");
                } else {
                    MessageHelpers.showMessage(getContext(), com.liskovsoft.smartyoutubetv2.common.R.string.not_supported_by_device);
                }""")
    replace(frag,"        ArrayList<String> matches = intent.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);",
        """        if (intent == null) return;
        ArrayList<String> matches = intent.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);""")
    replace(tagsbase,"        switch (getSearchData().getSpeechRecognizerType()) {",
        """        if (isFireTvDevice() && !hasNativeVoiceRecognizer()) {
            setSpeechRecognitionCallback(this::requestFireTvVoice);
            return;
        }
        switch (getSearchData().getSpeechRecognizerType()) {""")
    replace(tagsbase,'    @SuppressWarnings("deprecation")\n    private final SpeechRecognitionCallback mDefaultCallback = () -> {',
        """    private void requestFireTvVoice() {
        if (!isAdded() || getContext() == null) return;
        Intent intent = getRecognizerIntent();
        intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "pt-BR");
        try {
            if (intent.resolveActivity(getContext().getPackageManager()) != null) {
                startActivityForResult(intent, REQUEST_SPEECH);
                return;
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Fire TV external recognition unavailable");
        }
        fireTvKeyboardFallback("O Fire OS reserva o microfone do controle para Alexa. Use o teclado ou a pesquisa no celular vinculado.");
    }

    @SuppressWarnings("deprecation")
    private final SpeechRecognitionCallback mDefaultCallback = () -> {
        if (isFireTvDevice()) {
            requestFireTvVoice();
            return;
        }""")
    replace(tags,"            if (enableRecognition && isRecognitionAvailable()) {",
        "            if (enableRecognition && (isRecognitionAvailable() || isFireTvDevice())) {")
    replace(bar,"                stopRecognition();\n                playSearchFailure();",
        """                stopRecognition();
                playSearchFailure();
                if ("Amazon".equalsIgnoreCase(Build.MANUFACTURER)
                        && (error == SpeechRecognizer.ERROR_AUDIO
                        || error == SpeechRecognizer.ERROR_CLIENT
                        || error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                        || error == SpeechRecognizer.ERROR_SERVER)) {
                    mSearchTextEditor.post(() -> {
                        mSearchTextEditor.requestFocus();
                        mInputMethodManager.showSoftInput(mSearchTextEditor, InputMethodManager.SHOW_IMPLICIT);
                        android.widget.Toast.makeText(getContext(),
                                "Microfone indisponível no Fire OS. Use o teclado.",
                                android.widget.Toast.LENGTH_LONG).show();
                    });
                }""")
    replace(bar,"                if (matches != null) {\n                    if (DEBUG) Log.v(TAG, \"Got results\" + matches);",
        "                if (matches != null && !matches.isEmpty()) {\n                    if (DEBUG) Log.v(TAG, \"Got results\" + matches);")
    # Reset state when the system service cannot be bound; otherwise the mic button remains locked.
    replace(bar,"        } catch (SecurityException e) {\n            // MOD: Swallow the exception",
        """        } catch (SecurityException e) {
            stopRecognition();
            if ("Amazon".equalsIgnoreCase(Build.MANUFACTURER)) {
                mSearchTextEditor.post(() -> {
                    mSearchTextEditor.requestFocus();
                    mInputMethodManager.showSoftInput(mSearchTextEditor, InputMethodManager.SHOW_IMPLICIT);
                });
            }
            // MOD: Swallow the exception""")
    print("Fire TV voice: native service, explicit recognition intent, keyboard fallback and permission handling")

if __name__=="__main__":
    import sys
    patch_voice(sys.argv[1])
