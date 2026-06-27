package io.github.tehcneko.clipboardwhitelist;

import android.app.Application;

import androidx.annotation.NonNull;

import java.util.concurrent.CopyOnWriteArrayList;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public class App extends Application {

    private static volatile XposedService service;
    private static final CopyOnWriteArrayList<XposedServiceHelper.OnServiceListener> listeners = new CopyOnWriteArrayList<>();

    @Override
    public void onCreate() {
        super.onCreate();

        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
            @Override
            public void onServiceBind(@NonNull XposedService svc) {
                service = svc;
                for (var listener : listeners) {
                    listener.onServiceBind(svc);
                }
            }

            @Override
            public void onServiceDied(@NonNull XposedService svc) {
                service = null;
                for (var listener : listeners) {
                    listener.onServiceDied(svc);
                }
            }
        });
    }

    public static void addServiceListener(XposedServiceHelper.OnServiceListener listener) {
        listeners.add(listener);
        var svc = service;
        if (svc != null) listener.onServiceBind(svc);
    }

    public static void removeServiceListener(XposedServiceHelper.OnServiceListener listener) {
        listeners.remove(listener);
    }
}
