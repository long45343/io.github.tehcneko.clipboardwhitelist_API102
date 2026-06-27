package io.github.tehcneko.clipboardwhitelist;

import android.annotation.SuppressLint;
import android.util.Log;

import androidx.annotation.NonNull;

import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

@SuppressLint({"PrivateApi", "BlockedPrivateApi"})
public class Hook extends XposedModule {
    private static final String TAG = "ClipboardWhitelist";
    static volatile Set<String> whitelist;
    private final AtomicBoolean installed = new AtomicBoolean(false);

    @Override
    public void onModuleLoaded(@NonNull ModuleLoadedParam param) {
        log(Log.INFO, TAG, "event=module_loaded process=" + param.getProcessName()
                + " api=" + getApiVersion()
                + " framework=" + getFrameworkName()
                + " version=" + getFrameworkVersion());
    }

    @Override
    public void onSystemServerStarting(@NonNull SystemServerStartingParam param) {
        log(Log.INFO, TAG, "event=system_server_starting");

        var classLoader = param.getClassLoader();

        var preference = getRemotePreferences("clipboad_whitelist");
        whitelist = preference.getStringSet("whitelist", Set.of());
        log(Log.INFO, TAG, "event=config_loaded count=" + whitelist.size());

        preference.registerOnSharedPreferenceChangeListener((sharedPreferences, key) -> {
            if ("whitelist".equals(key)) {
                whitelist = preference.getStringSet("whitelist", Set.of());
                log(Log.INFO, TAG, "event=config_updated count=" + whitelist.size());
            }
        });

        try {
            installHooks(classLoader);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "event=install_failed", t);
        }
    }

    private void installHooks(ClassLoader classLoader) throws ClassNotFoundException, NoSuchMethodException {
        if (!installed.compareAndSet(false, true)) {
            log(Log.INFO, TAG, "event=install_skipped reason=already_installed");
            return;
        }

        var clipboardServiceClazz = classLoader.loadClass("com.android.server.clipboard.ClipboardService");
        var isDefaultImeMethod = clipboardServiceClazz.getDeclaredMethod("isDefaultIme", int.class, String.class);

        hook(isDefaultImeMethod)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept(chain -> {
                    var args = chain.getArgs();
                    if (args.size() < 2) {
                        return chain.proceed();
                    }
                    String packageName = (String) args.get(1);
                    if (packageName != null && whitelist.contains(packageName)) {
                        return true;
                    }
                    return chain.proceed();
                });

        log(Log.INFO, TAG, "event=hook_registered method=ClipboardService.isDefaultIme");
    }
}
