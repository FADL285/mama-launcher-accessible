package info.fadl.mamalauncher;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.CallLog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;
import info.fadl.mamalauncher.ui.CallLogRow;
import info.fadl.mamalauncher.ui.ContactEntry;
import java.text.DateFormat;
import java.util.Date;
import java.util.Set;
import java.util.function.BiConsumer;

/** Owns only the history tab; Contacts and call execution remain separate. */
final class CallHistoryController implements AutoCloseable {
  private final PhoneActivity activity;
  private final BiConsumer<View, Runnable> guard;
  private final CallLogWorker worker = new CallLogWorker();
  private final CallLogWatcher watcher;
  private boolean active, selected, missedOnly;
  private int limit = CallLogRepository.PAGE_SIZE;
  private int displayGeneration;
  private HistorySnapshot displayed;
  private int displayedGeneration;
  /** The bound page's missed calls were acknowledged on focus. Tracked apart
   *  from the snapshot itself: displayed stays bound for retryLabels() and
   *  open() even after acknowledgement. */
  private boolean missedAcked;
  private CallLogRepository.Result boundPage;
  private String anchor;
  private int anchorOffset, anchorPosition;
  private android.os.Parcelable scrollState;

  private void rememberPosition() {
    ListView list = activity.findViewById(R.id.history_list);
    if (boundPage == null || list.getChildCount() == 0) return;
    int position = list.getFirstVisiblePosition();
    if (position >= boundPage.entries.size()) return;
    if (position == 0 && list.getChildAt(0).getTop() >= list.getPaddingTop()) {
      scrollState = null;
      anchor = null;
      anchorPosition = anchorOffset = 0;
      return;
    }
    scrollState = list.onSaveInstanceState();
    anchor = boundPage.entries.get(position).identity();
    anchorPosition = position;
    anchorOffset = list.getChildAt(0).getTop() - list.getPaddingTop();
  }

  private void restorePosition(ListView list, CallLogRepository.Result page) {
    if (anchor == null || page.entries.isEmpty()) return;
    int position = Math.min(anchorPosition, page.entries.size() - 1);
    for (int i = 0; i < page.entries.size(); i++)
      if (anchor.equals(page.entries.get(i).identity())) {
        position = i;
        break;
      }
    if (scrollState != null) list.onRestoreInstanceState(scrollState);
    final int target = position, offset = anchorOffset, generation = displayGeneration;
    list.setSelectionFromTop(target, offset);
    list.getViewTreeObserver()
        .addOnPreDrawListener(
            new android.view.ViewTreeObserver.OnPreDrawListener() {
              private boolean positioned;

              public boolean onPreDraw() {
                if (!valid(generation) || list.getChildCount() == 0) {
                  list.getViewTreeObserver().removeOnPreDrawListener(this);
                  return true;
                }
                if (!positioned) {
                  positioned = true;
                  list.setSelectionFromTop(target, offset);
                  return false;
                }
                list.getViewTreeObserver().removeOnPreDrawListener(this);
                if (list.getFirstVisiblePosition() == target)
                  list.scrollListBy(list.getChildAt(0).getTop() - list.getPaddingTop() - offset);
                return true;
              }
            });
  }

  private boolean rendered;
  private android.view.ViewTreeObserver drawObserver;
  private final Runnable afterDraw =
      () -> {
        clearDrawWatch();
        focused();
      };
  private final android.view.ViewTreeObserver.OnDrawListener drawn =
      () -> {
        if (!rendered) {
          rendered = true;
          postAfterDraw();
        }
      };

  private void postAfterDraw() {
    activity.findViewById(android.R.id.content).post(afterDraw);
  }

  private void clearDrawWatch() {
    activity.findViewById(android.R.id.content).removeCallbacks(afterDraw);
    if (drawObserver != null && drawObserver.isAlive()) drawObserver.removeOnDrawListener(drawn);
    drawObserver = null;
  }

  CallHistoryController(PhoneActivity a, BiConsumer<View, Runnable> guard) {
    activity = a;
    this.guard = guard;
    watcher = new CallLogWatcher(a, this::refresh);
    guard.accept(
        a.findViewById(R.id.btn_allow_history),
        () -> {
          if (CallLogAccess.granted(a)) {
            refresh();
            return;
          }
          a.requestPermissions(
              new String[] {Manifest.permission.READ_CALL_LOG}, CallLogAccess.REQUEST);
        });
    guard.accept(a.findViewById(R.id.btn_history_not_now), () -> a.selectHistory(false));
    guard.accept(a.findViewById(R.id.btn_history_retry), this::refresh);
    guard.accept(a.findViewById(R.id.btn_history_labels_retry), this::retryLabels);
    guard.accept(
        a.findViewById(R.id.btn_history_settings),
        () -> {
          try {
            a.startActivity(
                new Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + a.getPackageName())));
          } catch (android.content.ActivityNotFoundException | SecurityException missing) {
            android.widget.Toast.makeText(
                    a, R.string.settings_unavailable, android.widget.Toast.LENGTH_LONG)
                .show();
          }
        });
    guard.accept(a.findViewById(R.id.btn_history_all), () -> filter(false));
    guard.accept(a.findViewById(R.id.btn_history_missed), () -> filter(true));
    guard.accept(
        a.findViewById(R.id.btn_history_more),
        () -> {
          if (limit < Integer.MAX_VALUE - CallLogRepository.PAGE_SIZE) {
            limit += CallLogRepository.PAGE_SIZE;
            refresh();
          }
        });
  }

  private void filter(boolean missed) {
    rememberPosition();
    boundPage = null;
    scrollState = null;
    anchor = null;
    anchorPosition = anchorOffset = 0;
    missedOnly = missed;
    limit = CallLogRepository.PAGE_SIZE;
    refresh();
  }

  void select(boolean value) {
    rememberPosition();
    clearDrawWatch();
    displayed = null;
    selected = value;
    displayGeneration++;
    worker.cancel();
    watcher.close();
    if (active && selected) {
      watcher.start();
      refresh();
    }
  }

  void resume() {
    active = true;
    if (selected) {
      watcher.start();
      refresh();
    }
  }

  void pause() {
    rememberPosition();
    active = false;
    clearDrawWatch();
    displayGeneration++;
    worker.cancel();
    watcher.close();
    displayed = null;
    ((ListView) activity.findViewById(R.id.history_list)).setAdapter(null);
    boundPage = null;
  }

  void focused() {
    // Acknowledge the bound page's missed calls once per page. The snapshot
    // stays bound afterwards: retryLabels() and open() rely on it.
    if (rendered && !missedAcked && displayed != null && valid(displayedGeneration) && activity.hasWindowFocus()) {
      try {
        MissedCallState.acknowledge(activity, displayed.pending);
        missedAcked = true;
      } catch (SecurityException revoked) {
        refresh();
      }
    }
  }

  void refresh() {
    if (!active || !selected) return;
    rememberPosition();
    clearDrawWatch();
    displayed = null;
    final int current = ++displayGeneration;
    boolean permission = CallLogAccess.granted(activity);
    show(permission ? R.string.history_loading : R.string.history_permission, !permission, false);
    if (!permission) {
      MissedCallState.permissionLost(activity);
      return;
    }
    watcher.start();
    final boolean filter = missedOnly;
    final int pageLimit = limit;
    worker.read(
        signal -> {
          // Pending snapshot BEFORE history read. A newly arriving call cannot be
          // acknowledged merely because it joined a later pending query.
          Set<String> pending = MissedCallState.read(activity, signal).pending;
          CallLogRepository.Result page =
              CallLogRepository.load(activity.getContentResolver(), filter, pageLimit, signal);
          signal.throwIfCanceled();
          // The page is the required data; labels load separately so a labels
          // failure can never take the call list down with it.
          return new HistorySnapshot(
              page,
              pending,
              new HistorySnapshot.ContactIndex(java.util.Collections.emptyList(), NumberRegion.current(activity)),
              HistorySnapshot.LABELS_LOADING);
        },
        snapshot -> {
          if (!valid(current)) {
            if (active
                && selected
                && current == displayGeneration
                && !CallLogAccess.granted(activity)) refresh();
            return;
          }
          bind(snapshot, current);
          if (!snapshot.page.entries.isEmpty()) loadLabels(snapshot, current);
        },
        () -> {
          if (active && selected) {
            if (!CallLogAccess.granted(activity)) refresh();
            else show(R.string.history_failed, false, true);
          }
        });
    selectFilter();
  }

  /**
   * Optional contact labels, read after the page is already on screen. Success
   * re-binds the same rows with names; failure keeps the numbers and shows a
   * retry affordance - the call list never depends on the labels read.
   */
  private void loadLabels(HistorySnapshot base, int generation) {
    worker.read(
        signal -> HistorySnapshot.contacts(activity, signal),
        contacts -> {
          if (!valid(generation)) return;
          HistorySnapshot resolved = base.withLabels(contacts, HistorySnapshot.LABELS_LOADED);
          if (contacts.size() > 0) {
            rebindLabels(resolved, generation);
          } else {
            // An empty resolution (permission declined, no contacts) changes
            // no row: skip the rebind so the list never moves for nothing -
            // but remember the state (fast taps) and clear any failure banner.
            activity.findViewById(R.id.history_labels_state).setVisibility(View.GONE);
            displayed = resolved;
            displayedGeneration = generation;
          }
        },
        () -> {
          if (valid(generation)) rebindLabels(base.withLabels(base.contacts, HistorySnapshot.LABELS_FAILED), generation);
        });
  }

  /** Retry ONLY the labels read against the page already on screen: the
   *  required call log is not reloaded, and a labels failure can never take
   *  the visible rows down. */
  private void retryLabels() {
    HistorySnapshot shown = displayed;
    if (shown != null && valid(displayedGeneration)) loadLabels(shown, displayedGeneration);
    else refresh();
  }

  /** The labels re-bind must never move the list: the same rows refresh in
   *  place through the existing adapter (stable ids keep the exact scroll
   *  position), and only the labels banner can appear or disappear. */
  private void rebindLabels(HistorySnapshot snapshot, int generation) {
    ListView list = activity.findViewById(R.id.history_list);
    android.widget.ListAdapter current = list.getAdapter();
    if (!(current instanceof RowsAdapter)) {
      bind(snapshot, generation);
      return;
    }
    RowsAdapter rows = (RowsAdapter) current;
    rows.snapshot = snapshot;
    rows.notifyDataSetChanged();
    activity
        .findViewById(R.id.history_labels_state)
        .setVisibility(
            snapshot.labelsState == HistorySnapshot.LABELS_FAILED
                    && !snapshot.page.entries.isEmpty()
                ? View.VISIBLE
                : View.GONE);
    displayed = snapshot;
    displayedGeneration = generation;
  }

  private boolean valid(int generation) {
    return active
        && selected
        && generation == displayGeneration
        && !activity.isFinishing()
        && !activity.isDestroyed()
        && CallLogAccess.granted(activity);
  }

  private void selectFilter() {
    for (int id : new int[] {R.id.btn_history_all, R.id.btn_history_missed}) {
      boolean yes = id == (missedOnly ? R.id.btn_history_missed : R.id.btn_history_all);
      info.fadl.mamalauncher.ui.PhoneUi.select(
          activity.findViewById(android.R.id.content), id, yes);
    }
  }

  private void bind(HistorySnapshot snapshot, int generation) {
    ListView list = activity.findViewById(R.id.history_list);
    activity.findViewById(R.id.history_filters).setVisibility(View.VISIBLE);
    activity
        .findViewById(R.id.history_labels_state)
        .setVisibility(
            snapshot.labelsState == HistorySnapshot.LABELS_FAILED
                    && !snapshot.page.entries.isEmpty()
                ? View.VISIBLE
                : View.GONE);
    activity
        .findViewById(R.id.history_state)
        .setVisibility(snapshot.page.entries.isEmpty() ? View.VISIBLE : View.GONE);
    ((TextView) activity.findViewById(R.id.history_message)).setText(R.string.history_empty);
    list.setVisibility(snapshot.page.entries.isEmpty() ? View.GONE : View.VISIBLE);
    activity.findViewById(R.id.btn_allow_history).setVisibility(View.GONE);
    activity.findViewById(R.id.btn_history_not_now).setVisibility(View.GONE);
    activity.findViewById(R.id.btn_history_settings).setVisibility(View.GONE);
    activity.findViewById(R.id.history_permission_help).setVisibility(View.GONE);
    activity.findViewById(R.id.btn_history_retry).setVisibility(View.GONE);
    activity
        .findViewById(R.id.btn_history_more)
        .setVisibility(snapshot.page.more ? View.VISIBLE : View.GONE);
    list.setAdapter(new RowsAdapter(snapshot));
    restorePosition(list, snapshot.page);
    boundPage = snapshot.page;
    // Wait for a real window draw, then validate again after the frame.
    displayed = snapshot;
    displayedGeneration = generation;
    missedAcked = false; // a newly bound page is acknowledged once, on focus
    rendered = false;
    drawObserver = activity.findViewById(android.R.id.content).getViewTreeObserver();
    drawObserver.addOnDrawListener(drawn);
  }

  /** The rows of one page; labels can refresh in place (stable ids keep the
   *  user's scroll position - no re-attach, no restore cycle). */
  private final class RowsAdapter extends BaseAdapter {
    HistorySnapshot snapshot;

    RowsAdapter(HistorySnapshot snapshot) {
      this.snapshot = snapshot;
    }

    public int getCount() {
      return snapshot.page.entries.size();
    }

    public Object getItem(int p) {
      return snapshot.page.entries.get(p);
    }

    public boolean hasStableIds() {
      return true;
    }

    public long getItemId(int p) {
      return snapshot.page.entries.get(p).id;
    }

    public View getView(int p, View old, ViewGroup parent) {
      CallLogEntry row = snapshot.page.entries.get(p);
      ContactEntry contact =
          activity.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                  == PackageManager.PERMISSION_GRANTED
              ? snapshot.contact(row)
              : null;
      CallLogRow view = old instanceof CallLogRow ? (CallLogRow) old : new CallLogRow(activity);
      view.bind(
          title(row, contact),
          row.callable() && contact != null ? row.number : "",
          detail(row),
          row.callable() && (contact == null || contact.name.isEmpty()),
          typeDirection(row.type));
      guard.accept(view, () -> open(row));
      return view;
    }
  }

  private void show(int message, boolean permission, boolean retry) {
    ((ListView) activity.findViewById(R.id.history_list)).setAdapter(null);
    boundPage = null;
    activity.findViewById(R.id.history_filters).setVisibility(View.GONE);
    activity.findViewById(R.id.history_labels_state).setVisibility(View.GONE);
    activity.findViewById(R.id.history_list).setVisibility(View.GONE);
    activity.findViewById(R.id.history_state).setVisibility(View.VISIBLE);
    ((TextView) activity.findViewById(R.id.history_message)).setText(message);
    activity
        .findViewById(R.id.btn_allow_history)
        .setVisibility(permission ? View.VISIBLE : View.GONE);
    activity
        .findViewById(R.id.btn_history_not_now)
        .setVisibility(permission ? View.VISIBLE : View.GONE);
    boolean recovery = permission && Prefs.get(activity).getBoolean(CallLogAccess.DENIED, false);
    activity
        .findViewById(R.id.btn_history_settings)
        .setVisibility(recovery ? View.VISIBLE : View.GONE);
    activity
        .findViewById(R.id.history_permission_help)
        .setVisibility(recovery ? View.VISIBLE : View.GONE);
    activity.findViewById(R.id.btn_history_retry).setVisibility(retry ? View.VISIBLE : View.GONE);
    activity.findViewById(R.id.btn_history_more).setVisibility(View.GONE);
  }

  private String title(CallLogEntry row, ContactEntry contact) {
    if (row.presentation != CallLog.Calls.PRESENTATION_ALLOWED)
      return activity.getString(R.string.history_private);
    if (!row.callable()) return activity.getString(R.string.history_unknown_number);
    return contact != null && !contact.name.isEmpty() ? contact.name : row.number;
  }

  private String detail(CallLogEntry row) {
    return activity.getString(typeLabel(row.type))
        + " · "
        + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(new Date(row.date));
  }

  static info.fadl.mamalauncher.ui.CallDirectionView.Direction typeDirection(int type) {
    switch (type) {
      case CallLog.Calls.INCOMING_TYPE:
        return info.fadl.mamalauncher.ui.CallDirectionView.Direction.INCOMING;
      case CallLog.Calls.OUTGOING_TYPE:
        return info.fadl.mamalauncher.ui.CallDirectionView.Direction.OUTGOING;
      case CallLog.Calls.MISSED_TYPE:
        return info.fadl.mamalauncher.ui.CallDirectionView.Direction.MISSED;
      case CallLog.Calls.REJECTED_TYPE:
        return info.fadl.mamalauncher.ui.CallDirectionView.Direction.REJECTED;
      case CallLog.Calls.BLOCKED_TYPE:
        return info.fadl.mamalauncher.ui.CallDirectionView.Direction.BLOCKED;
      default:
        return info.fadl.mamalauncher.ui.CallDirectionView.Direction.UNKNOWN;
    }
  }

  static int typeLabel(int type) {
    switch (type) {
      case CallLog.Calls.INCOMING_TYPE:
        return R.string.history_incoming;
      case CallLog.Calls.OUTGOING_TYPE:
        return R.string.history_outgoing;
      case CallLog.Calls.MISSED_TYPE:
        return R.string.history_missed_type;
      case CallLog.Calls.REJECTED_TYPE:
        return R.string.history_rejected;
      case CallLog.Calls.BLOCKED_TYPE:
        return R.string.history_blocked;
      default:
        return R.string.history_other;
    }
  }

  private void open(CallLogEntry row) {
    if (!row.callable()) {
      new AlertDialog.Builder(activity)
          .setMessage(title(row, null) + "\n" + detail(row))
          .setPositiveButton(android.R.string.ok, null)
          .show();
      return;
    }
    // A tap opens immediately from what is already known: the bound labels
    // when they loaded, the raw number when they failed. Only a still-running
    // first labels read makes the tap wait for it.
    HistorySnapshot shown = displayed;
    if (shown != null && shown.labelsState == HistorySnapshot.LABELS_LOADED) {
      ContactEntry contact =
          activity.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                  == PackageManager.PERMISSION_GRANTED
              ? shown.contacts.find(row.number)
              : null;
      openConfirmation(row, contact);
      return;
    }
    if (shown != null && shown.labelsState == HistorySnapshot.LABELS_FAILED) {
      openConfirmation(row, null);
      return;
    }
    final int current = ++displayGeneration;
    worker.read(
        signal -> HistorySnapshot.contacts(activity, signal),
        contacts -> {
          if (!valid(current)) return;
          ContactEntry contact =
              activity.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                      == PackageManager.PERMISSION_GRANTED
                  ? contacts.find(row.number)
                  : null;
          openConfirmation(row, contact);
        },
        () -> {
          // Labels are optional: a failed or blocked label read must not stop
          // a callable row from opening confirmation with the raw number.
          if (valid(current)) openConfirmation(row, null);
        });
  }

  /** One confirmation per tap burst, like contact tiles: a double tap (or a
   *  tap landing just as a lookup completes) must not stack two call screens.
   *  The latch is taken only when a screen actually opens, so a superseded
   *  lookup never leaves the rows unresponsive; onResume releases it. */
  private void openConfirmation(CallLogEntry row, ContactEntry contact) {
    if (!activity.beginNavigation()) return;
    activity.startActivity(ConfirmCallActivity.intentFor(activity, callableTarget(row, contact)));
  }

  private ContactEntry callableTarget(CallLogEntry row, ContactEntry contact) {
    return new ContactEntry(
        contact == null ? -1 : contact.id,
        title(row, contact),
        java.util.Collections.singletonList(new ContactEntry.PhoneNumber(row.number, "")),
        contact == null ? null : contact.photoUri,
        contact != null && contact.starred,
        contact == null ? null : contact.photoVersion);
  }

  @Override
  public void close() {
    pause();
    worker.close();
  }
}
