package com.kimrosil.sproutknightrpg;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.Toast;

/**
 * AppWidgetProvider for 'Campfire Rest & Dewdrop Harvester'.
 * Provides home-screen interactive dewdrop harvesting and campfire revitalization callbacks.
 */
public class CampfireWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_HARVEST_DEWDROPS = "com.kimrosil.sproutknightrpg.ACTION_HARVEST_DEWDROPS";
    public static final String ACTION_REST_CAMPFIRE = "com.kimrosil.sproutknightrpg.ACTION_REST_CAMPFIRE";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    public static void updateAppWidget(Context context, AppWidgetManager appWidgetManager, int appWidgetId) {
        DatabaseHelper dbHelper = new DatabaseHelper(context);
        DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
        dbHelper.close();

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_campfire);
        views.setTextViewText(R.id.tvWidgetDewdrops, "💧 " + hero.dewdrops + " Dew");
        views.setTextViewText(R.id.tvWidgetHeroStatus, "Lv." + hero.level + " Knight • HP " + hero.currentHp + "/" + hero.maxHp);

        // Open App when root is clicked
        Intent openAppIntent = new Intent(context, MainActivity.class);
        PendingIntent openAppPendingIntent = PendingIntent.getActivity(
                context, 0, openAppIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widgetRoot, openAppPendingIntent);

        // Harvest callback
        Intent harvestIntent = new Intent(context, CampfireWidgetProvider.class);
        harvestIntent.setAction(ACTION_HARVEST_DEWDROPS);
        PendingIntent harvestPendingIntent = PendingIntent.getBroadcast(
                context, 1, harvestIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.btnWidgetHarvest, harvestPendingIntent);

        // Rest callback
        Intent restIntent = new Intent(context, CampfireWidgetProvider.class);
        restIntent.setAction(ACTION_REST_CAMPFIRE);
        PendingIntent restPendingIntent = PendingIntent.getBroadcast(
                context, 2, restIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.btnWidgetRest, restPendingIntent);

        appWidgetManager.updateAppWidget(appWidgetId, views);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();

        if (ACTION_HARVEST_DEWDROPS.equals(action)) {
            DatabaseHelper dbHelper = new DatabaseHelper(context);
            DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
            int harvested = 8 + (hero.level * 2);
            hero.dewdrops += harvested;
            dbHelper.saveHeroStats(hero);
            dbHelper.close();

            Toast.makeText(context, "Harvested " + harvested + " morning Dewdrops from forest moss! 💧", Toast.LENGTH_SHORT).show();
            updateAllWidgets(context);
        } else if (ACTION_REST_CAMPFIRE.equals(action)) {
            DatabaseHelper dbHelper = new DatabaseHelper(context);
            dbHelper.restCampfire();
            dbHelper.close();

            Toast.makeText(context, "Campfire embers restored HP & MP to full! 🏕️", Toast.LENGTH_SHORT).show();
            updateAllWidgets(context);
        }
    }

    public static void updateAllWidgets(Context context) {
        AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(context);
        ComponentName thisWidget = new ComponentName(context, CampfireWidgetProvider.class);
        int[] appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget);
        for (int id : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, id);
        }
    }
}
