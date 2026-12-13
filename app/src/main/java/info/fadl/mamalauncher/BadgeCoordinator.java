package info.fadl.mamalauncher;

import android.content.Context;
import android.view.View;
import info.fadl.mamalauncher.ui.UiBinder;
import java.util.HashMap;
import java.util.Map;

/** Foreground badge owner. Source state never changes the underlying notification.
 *  D-07: the Phone tile carries no badge. The launcher does not read the call
 *  log, and the missed-call count is not rebuilt from the phone app's
 *  notifications or any other source. */
final class BadgeCoordinator implements AutoCloseable {
  private final Context context;
  private final Map<String, View> tiles = new HashMap<>();
  private final Runnable notifications = this::bind;

  BadgeCoordinator(Context context) {
    this.context = context;
  }

  void clearTiles() {
    tiles.clear();
  }

  void tile(String pkg, View tile) {
    tiles.put(pkg, tile);
    bind();
  }

  void start() {
    NotificationBadgeStore.listen(notifications);
    NotificationAccess.refresh(context);
    bind();
  }

  void stop() {
    NotificationBadgeStore.unlisten(notifications);
  }

  private void bind() {
    for (Map.Entry<String, View> tile : tiles.entrySet()) {
      boolean dot =
          !AppSelection.PHONE.equals(tile.getKey())
              && BuildConfig.NOTIFICATION_ACCESS
              && NotificationBadgeStore.has(tile.getKey());
      UiBinder.bindHomeBadge(
          tile.getValue(), dot ? -2 : 0, context.getString(R.string.has_notifications));
    }
  }

  @Override
  public void close() {
    stop();
    tiles.clear();
  }
}
