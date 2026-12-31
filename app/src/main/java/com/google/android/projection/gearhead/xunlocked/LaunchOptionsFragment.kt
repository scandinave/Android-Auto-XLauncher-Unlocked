package com.google.android.projection.gearhead.xunlocked

//region Imports

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.projection.gearhead.xunlocked.databinding.FragmentLaunchOptionsBinding
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

//endregion Imports

/** The main [Fragment] subclass of Android Auto - XLauncher Unlocked */
class LaunchOptionsFragment : Fragment() {

    //region Initialization

    // Initialize fragment bindings
    private var _binding: FragmentLaunchOptionsBinding? = null
    private val binding get() = _binding!!

    // Initialize static helpers
    private val logTag: String = "AndroidAuto-LauncherUnlocked"
    private val aaPackageName: String = "com.google.android.projection.gearhead"
    private val aaMaterial3Settings: String = ".companion.settings.Material3SettingsActivity"
    private val aaSettingsAction: String = "$aaPackageName.SETTINGS"
    private val aaDefaultSettings: String = "$aaPackageName.companion.settings.DefaultSettingsActivity"
    private val defaultSettingsKey: String = "settings"

    // su blocks until the command ends: run it out of the UI thread, one at a time
    private val suExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    // Initialize settings
    private var defaultActivityName: String? = ""
    private var useDefault: Boolean = false
    private lateinit var settings: SharedPreferences

    @Suppress("RedundantNullableReturnType")
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {

        _binding = FragmentLaunchOptionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    /** Constructor for the main view fragment */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Load the stored settings if existing
        settings = this.requireActivity().getSharedPreferences("pref", Context.MODE_PRIVATE)
        useDefault = settings.getBoolean("use_default", false)
        defaultActivityName = settings.getString("default_activity_name", "")

        // Setup the default checkbox
        binding.checkboxDefault.isChecked = useDefault
        binding.checkboxDefault.setOnClickListener { toggleUseDefault() }

        // Setup all the launcher options
        binding.buttonSettings.setOnClickListener { launchDefaultSettings() }
        binding.buttonMaterial3.setOnClickListener { launchMaterial3Settings() }
        binding.buttonTroubleshooter.setOnClickListener { launchTroubleshooter() }
        binding.buttonDeveloperSettings.setOnClickListener { launchDeveloperSettings() }
        binding.buttonEngineerSettings.setOnClickListener { launchEngineerSettings() }
        binding.buttonAppQualityTester.setOnClickListener { launchAppQualityTester() }
        binding.buttonFeedbackReports.setOnClickListener { launchFeedbackReports() }
        binding.buttonPrimesEvents.setOnClickListener { launchPrimesEvents() }
        binding.buttonAssistantShortcut.setOnClickListener { launchAssistantShortcuts() }
        binding.buttonAppLauncher.setOnClickListener { launchAppLauncher() }

        // Launch the default launcher option if used
        if (useDefault && defaultActivityName != "") { launchDefault() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onDestroy() {
        super.onDestroy()
        suExecutor.shutdown()
    }

    //endregion Initialization

    // region Launcher Options

    /** Launch the configured default activity */
    private fun launchDefault() {
        val activityName = defaultActivityName ?: return
        // "classic" is the value stored by XLauncher <= 3.0.0 for the same no-root entry point
        if (activityName.equals(defaultSettingsKey, true) || activityName.equals("classic", true)) {
            launchDefaultSettings()
        }
        else { runSuLaunch(activityName) }
    }

    /**
     * Launch the Android Auto settings with their default style, without root
     * (Material3 on recent Android Auto versions, classic on older ones).
     * Uses the exported settings entry point of Android Auto, the one opened by
     * Android Settings => Connected devices => Connection preferences => Android Auto.
     * (VnLaunchPadInternalActivity no longer opens the settings since AA 18.x)
     */
    private fun launchDefaultSettings() {
        Log.i(logTag, "Attempting to launch AA settings...")
        updateDefaultActivityName(defaultSettingsKey)
        val intents = listOf(
            Intent(aaSettingsAction).setPackage(aaPackageName),
            Intent().setComponent(ComponentName(aaPackageName, aaDefaultSettings)))

        for (intent in intents) {
            try {
                startActivity(intent)
                Log.i(logTag, "Launched AA settings with $intent")
                return
            } catch (ex: ActivityNotFoundException) {
                Log.w(logTag, "Could not launch AA settings with $intent: $ex")
            } catch (ex: SecurityException) {
                Log.w(logTag, "Could not launch AA settings with $intent: $ex")
            }
        }
        showToast(getString(R.string.error_settings_not_found))
    }

    /** Launch an Android Auto activity by activity name + update the default if used */
    private fun launchSuAndroidAutoActivity(activityName: String) {
        updateDefaultActivityName(activityName)
        runSuLaunch(activityName)
    }

    /** Launch an Android Auto activity as root out of the UI thread, report failures */
    private fun runSuLaunch(activityName: String) {
        val appContext = requireContext().applicationContext
        val shortName = activityName.substringAfterLast('.')
        Log.i(logTag, "Attempting to launch AA $shortName as root...")

        suExecutor.execute {
            val result = Su.launchAndroidAutoActivity(activityName)
            Log.i(logTag, "Launch of AA $shortName: $result")
            val message = when (result) {
                Su.Result.ROOT_DENIED -> appContext.getString(R.string.error_root_denied)
                Su.Result.FAILED -> appContext.getString(R.string.error_launch_failed, shortName)
                else -> null
            }
            if (message != null) {
                mainHandler.post { Toast.makeText(appContext, message, Toast.LENGTH_LONG).show() }
            }
        }
    }

    /** Launch the Android Auto Material3 settings activity + update the default if used */
    private fun launchMaterial3Settings() {
        launchSuAndroidAutoActivity(aaPackageName + aaMaterial3Settings)
    }

    /** Launch the Android Auto Troubleshooter activity + update the default if used */
    private fun launchTroubleshooter() {
        launchSuAndroidAutoActivity(
            "com.google.android.apps.auto" +
                    ".components.settings.troubleshooter.TroubleshooterActivity")
    }

    /** Launch the Android Auto Developer settings activity + update the default if used */
    private fun launchDeveloperSettings() {
        launchSuAndroidAutoActivity(
            "$aaPackageName.companion.devsettings.DeveloperSettingsActivity")
    }

    /** Launch the Android Auto Engineer settings activity + update the default if used */
    private fun launchEngineerSettings() {
        launchSuAndroidAutoActivity(
            "$aaPackageName.companion.settings.EngineerSettingsActivity")
    }

    /** Launch the Android Auto App Quality Tester activity + update the default if used */
    private fun launchAppQualityTester() {
        launchSuAndroidAutoActivity(
            "$aaPackageName.companion.devsettings.AppQualityTesterActivity")
    }

    /** Launch the Android Auto Feedback Reports activity + update the default if used */
    private fun launchFeedbackReports() {
        launchSuAndroidAutoActivity(
            "$aaPackageName.companion.feedback.FeedbackListActivity")
    }

    /** Launch the Android Auto PRIMES Events activity + update the default if used */
    private fun launchPrimesEvents() {
        launchSuAndroidAutoActivity(
            "com.google.android.libraries.performance.primes.debug.PrimesEventActivity")
    }

    /** Launch the Android Auto Assistant Shortcuts activity + update the default if used */
    private fun launchAssistantShortcuts() {
        launchSuAndroidAutoActivity(
            "$aaPackageName.companion.settings.AddAssistantShortcutActivity")
    }

    /** Launch the Android Auto App Launcher activity + update the default if used */
    private fun launchAppLauncher() {
        launchSuAndroidAutoActivity(
            "$aaPackageName.companion.settings.LauncherAppSettingsActivity")
    }

    // endregion Launcher Options

    //region Helpers

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /** Show a long toast from the UI thread */
    private fun showToast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    /** Toggle the use default launch option setting */
    private fun toggleUseDefault() {
        useDefault = !useDefault
        settings.edit().putBoolean("use_default", useDefault).apply()
        binding.checkboxDefault.isChecked = useDefault

        // Clear the default activity name if not using a default launch option
        updateDefaultActivityName()
    }

    /** Update the default activity name, clear if not using a default */
    private fun updateDefaultActivityName(activityName: String = "") {
        defaultActivityName = if (useDefault) activityName else ""
        settings.edit().putString("default_activity_name", defaultActivityName).apply()
    }

    //endregion Helpers
}
