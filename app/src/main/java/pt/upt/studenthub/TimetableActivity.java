package pt.upt.studenthub;

import android.os.Bundle;
import android.os.StrictMode;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import java.util.List;

/**
 * Module 1 - timetable synchronised in the background (Week 6: ExecutorService + Handler + ViewModel).
 */
public class TimetableActivity extends AppCompatActivity {

    public static final String EXTRA_STUDENT_NAME = "pt.upt.studenthub.STUDENT_NAME";
    private static final String KEY_TAPS = "key_taps";

    private TimetableViewModel viewModel;
    private TextView tvStatus;
    private ProgressBar progressBar;
    private Button btnSync;
    private Button btnCancel;
    private Button btnTap;
    private LinearLayout sessionsContainer;

    private int taps = 0; // TR8: saved with onSaveInstanceState, NOT in the ViewModel

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_timetable); // layout or layout-land (FR12)

        // Week 5: Up navigation (parent declared in the manifest) - FR11
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        // Week 4: read the Intent extra (FR3)
        String name = getIntent().getStringExtra(EXTRA_STUDENT_NAME);
        if (name == null) {
            name = "";
        }
        TextView tvTitle = findViewById(R.id.tvTitle);
        tvTitle.setText(getString(R.string.timetable_title, name));

        tvStatus = findViewById(R.id.tvStatus);
        progressBar = findViewById(R.id.progressBar);
        btnSync = findViewById(R.id.btnSync);
        btnCancel = findViewById(R.id.btnCancel);
        btnTap = findViewById(R.id.btnTap);
        sessionsContainer = findViewById(R.id.sessionsContainer);

        // Week 5: small UI state restored from the Bundle (FR13)
        if (savedInstanceState != null) {
            taps = savedInstanceState.getInt(KEY_TAPS, 0);
        }
        updateTapButton();

        // Week 6: same ViewModel instance after rotation
        viewModel = new ViewModelProvider(this).get(TimetableViewModel.class);

        btnSync.setOnClickListener(v ->
                viewModel.startSync(getResources().getStringArray(R.array.sessions)));
        btnCancel.setOnClickListener(v -> viewModel.cancelSync());
        btnTap.setOnClickListener(v -> {   // FR9: proof of responsiveness
            taps++;
            updateTapButton();
        });

        // Observers: called on the UI thread, only while the Activity is visible
        viewModel.getProgress().observe(this, p -> {
            progressBar.setProgress(p);
            if (viewModel.getTaskKind().getValue() == TimetableViewModel.TaskKind.POST_VALUE) {
                // E2 evidence: compare with "worker posted 100 values" in Logcat
                Log.d(TimetableViewModel.TAG_E2, "observer received progress=" + p);
            }
            if (viewModel.getState().getValue() == TimetableViewModel.State.RUNNING) {
                refreshStatus();
            }
        });
        viewModel.getSessions().observe(this, this::renderSessions);
        viewModel.getState().observe(this, this::renderState);

        // E1: result of the weekly workload (shown once, then consumed)
        viewModel.getWorkloadHours().observe(this, hours -> {
            if (hours == null) {
                return;
            }
            Toast.makeText(this,
                    getString(R.string.msg_workload, hours, hours / 2),
                    Toast.LENGTH_LONG).show();
            viewModel.consumeWorkload();
        });
    }

    private void updateTapButton() {
        btnTap.setText(getString(R.string.btn_tap, taps));
    }

    private void renderState(TimetableViewModel.State s) {
        boolean running = s == TimetableViewModel.State.RUNNING;
        btnSync.setEnabled(!running);   // FR8
        btnCancel.setEnabled(running);  // FR8
        refreshStatus();
        invalidateOptionsMenu();        // refresh enabled state of the menu items
    }

    /** Builds the status text from the current state, task kind and progress. */
    private void refreshStatus() {
        TimetableViewModel.State s = viewModel.getState().getValue();
        TimetableViewModel.TaskKind kind = viewModel.getTaskKind().getValue();
        Integer p = viewModel.getProgress().getValue();
        int pct = p == null ? 0 : p;
        boolean isSync = kind == null || kind == TimetableViewModel.TaskKind.SYNC;
        String label = isSync ? "" : getString(kindLabel(kind));

        if (s == null) {
            return;
        }
        switch (s) {
            case IDLE:
                tvStatus.setText(R.string.status_idle);
                break;
            case RUNNING:
                tvStatus.setText(isSync
                        ? getString(R.string.status_running, pct)
                        : getString(R.string.status_task_running, label, pct));
                break;
            case DONE:
                if (isSync) {
                    List<String> items = viewModel.getSessions().getValue();
                    tvStatus.setText(getString(R.string.status_done,
                            items == null ? 0 : items.size()));
                } else {
                    tvStatus.setText(getString(R.string.status_task_done, label));
                }
                break;
            case CANCELLED:
                tvStatus.setText(isSync
                        ? getString(R.string.status_cancelled)
                        : getString(R.string.status_task_cancelled, label));
                break;
        }
    }

    private int kindLabel(TimetableViewModel.TaskKind kind) {
        return kind == TimetableViewModel.TaskKind.CPU
                ? R.string.kind_cpu
                : R.string.kind_post_value;
    }

    /** Adds only the new sessions; each one enters with an XML animation (FR5). */
    private void renderSessions(List<String> items) {
        if (items.size() < sessionsContainer.getChildCount()) {
            sessionsContainer.removeAllViews(); // list was cleared/restarted
        }
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_s);
        for (int i = sessionsContainer.getChildCount(); i < items.size(); i++) {
            TextView tv = new TextView(this);
            tv.setText(items.get(i));
            tv.setTextAppearance(android.R.style.TextAppearance_Material_Medium);
            tv.setMinHeight(getResources().getDimensionPixelSize(R.dimen.touch_target));
            tv.setPadding(0, pad, 0, pad);
            sessionsContainer.addView(tv);
            tv.startAnimation(AnimationUtils.loadAnimation(this, R.anim.item_enter));
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_TAPS, taps);
    }

    // ---------------- Options Menu (Week 5) ----------------

    /**
     * Inflates the options menu of the timetable screen.
     */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_timetable, menu);
        return true;
    }

    /**
     * Enables or disables the menu items according to the state of the task.
     */
    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        boolean notRunning = viewModel.getState().getValue()
                != TimetableViewModel.State.RUNNING;
        menu.findItem(R.id.action_clear).setEnabled(notRunning); // FR10
        // Extension tasks share the single worker: only start them when idle
        menu.findItem(R.id.action_workload).setEnabled(notRunning);
        menu.findItem(R.id.action_post_value).setEnabled(notRunning);
        menu.findItem(R.id.action_cpu_task).setEnabled(notRunning);
        return super.onPrepareOptionsMenu(menu);
    }

    /**
     * Handles the menu items of the timetable screen.
     */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_clear) {
            viewModel.clear();
            return true;
        } else if (id == R.id.action_block_ui) {
            blockUiThreadOnPurpose();
            return true;
        } else if (id == R.id.action_workload) {
            viewModel.computeWorkload();          // E1
            return true;
        } else if (id == R.id.action_post_value) {
            viewModel.startPostValueExperiment(); // E2
            return true;
        } else if (id == R.id.action_cpu_task) {
            viewModel.startCpuTask();             // E3
            return true;
        } else if (id == R.id.action_about) {
            AboutDialog.show(this);
            return true;
        }
        // android.R.id.home (Up) is handled by AppCompatActivity
        return super.onOptionsItemSelected(item);
    }

    /** BAD PRACTICE - demonstration only (jank / ANR / StrictMode). FR10 */
    private void blockUiThreadOnPurpose() {
        StrictMode.noteSlowCall("Blocking the UI thread on purpose");
        try {
            Thread.sleep(6000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Toast.makeText(this, R.string.msg_blocked, Toast.LENGTH_SHORT).show();
    }
}
