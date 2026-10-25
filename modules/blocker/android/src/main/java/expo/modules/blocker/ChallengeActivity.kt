package expo.modules.blocker

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.security.SecureRandom

/**
 * The typing challenge for one rule (an app, site, keyword or [Rules.GUARD], see [Rules]).
 * Opened from the block screen ("Unlock", unlocks the rule for 10 minutes) or from the
 * lists in the app (removes the rule).
 *
 * Success: type all 120 characters within 90 seconds.
 * Failure: time runs out, "Give up", or leaving the screen. Failure starts the cooldown.
 * Nothing typed here is stored or logged.
 */
class ChallengeActivity : Activity() {
  companion object {
    const val MODE_UNLOCK = "unlock"
    const val MODE_REMOVE = "remove"

    private const val LENGTH = 120
    private const val TIME_LIMIT_MS = 90_000L

    // No look-alike characters: no 0/o, 1/l/i.
    private const val ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"

    private const val ONE_AT_A_TIME = "Type one character at a time."
    private const val EXTRA_KEY = "ruleKey"
    private const val EXTRA_MODE = "mode"

    fun start(context: Context, key: String, mode: String) {
      val intent = Intent(context, ChallengeActivity::class.java)
        .putExtra(EXTRA_KEY, key)
        .putExtra(EXTRA_MODE, mode)
      if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
    }

    private fun randomCode(): String {
      val random = SecureRandom()
      return buildString {
        repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
      }
    }
  }

  private val handler = Handler(Looper.getMainLooper())
  private val code = randomCode()
  private var deadline = 0L

  // Set once the result (success or failure) has been handled.
  private var done = false

  private lateinit var ruleKey: String
  private lateinit var challengeMode: String
  private lateinit var timerView: TextView
  private lateinit var codeView: TextView
  private lateinit var progressView: TextView
  private lateinit var messageView: TextView
  private lateinit var input: EditText

  private val tick = object : Runnable {
    override fun run() {
      val remaining = deadline - SystemClock.elapsedRealtime()
      if (remaining <= 0) {
        fail("Time is up.")
        return
      }
      timerView.text = formatRemaining(remaining)
      timerView.setTextColor(if (remaining <= 15_000L) Palette.error else Palette.accent)
      handler.postDelayed(this, 250L)
    }
  }

  // True when the last edit was rejected by oneCharacterAtATime.
  private var rejected = false

  // Rejects any edit that adds more than one character at once (paste, swipe, voice input).
  // Returning the replaced text keeps the field unchanged.
  private val oneCharacterAtATime = InputFilter { _, start, end, dest, dstart, dend ->
    rejected = (end - start) - (dend - dstart) > 1
    if (rejected) {
      messageView.text = ONE_AT_A_TIME
      dest.subSequence(dstart, dend)
    } else {
      null
    }
  }

  // Hides the cut/copy/paste menus.
  private val noMenu = object : ActionMode.Callback {
    override fun onCreateActionMode(actionMode: ActionMode?, menu: Menu?): Boolean = false
    override fun onPrepareActionMode(actionMode: ActionMode?, menu: Menu?): Boolean = false
    override fun onActionItemClicked(actionMode: ActionMode?, item: MenuItem?): Boolean = false
    override fun onDestroyActionMode(actionMode: ActionMode?) {}
  }

  private val watcher = object : TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
    override fun afterTextChanged(s: Editable?) {
      val typed = s?.toString() ?: ""
      render(typed)
      if (typed == code) succeed()
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val key = intent.getStringExtra(EXTRA_KEY)
    val mode = intent.getStringExtra(EXTRA_MODE)?.takeIf { it == MODE_UNLOCK || it == MODE_REMOVE }
    // Only existing rules, and the guard can only be unlocked (it ends with the last rule).
    if (key.isNullOrEmpty() || mode == null || !Rules.exists(this, key) ||
      (key == Rules.GUARD && mode == MODE_REMOVE)
    ) {
      done = true
      finish()
      return
    }
    ruleKey = key
    challengeMode = mode

    val cooldown = Rules.cooldownRemaining(this)
    if (cooldown > 0) {
      done = true
      toast("Try again in ${formatRemaining(cooldown)}.")
      finish()
      return
    }

    // FLAG_SECURE keeps the code out of screenshots and the recents preview.
    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    window.setBackgroundDrawable(ColorDrawable(Palette.background))
    setContentView(buildLayout())
    render("")
    input.requestFocus()

    deadline = SystemClock.elapsedRealtime() + TIME_LIMIT_MS
    handler.post(tick)
  }

  override fun onStop() {
    super.onStop()
    // Leaving the screen (Home, Back, Recents, screen off) counts as a failure,
    // otherwise the cooldown could be skipped by backing out before time runs out.
    if (!done) fail("You left the challenge.")
  }

  override fun onDestroy() {
    handler.removeCallbacks(tick)
    super.onDestroy()
  }

  private fun succeed() {
    if (done) return
    done = true
    handler.removeCallbacks(tick)
    val name = Rules.describe(this, ruleKey)
    if (challengeMode == MODE_REMOVE) {
      Rules.remove(this, ruleKey)
      toast("No longer blocked: $name")
    } else {
      Rules.unlock(this, ruleKey)
      toast("Unlocked for 10 minutes: $name")
      // An app is reopened. For a site, keyword or Settings page, finishing returns to it.
      if (Rules.isApp(ruleKey)) {
        packageManager.getLaunchIntentForPackage(ruleKey)?.let {
          startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
      }
    }
    finish()
  }

  private fun fail(reason: String) {
    if (done) return
    done = true
    handler.removeCallbacks(tick)
    Rules.startCooldown(this)
    toast("$reason Try again in ${formatRemaining(Rules.COOLDOWN_MS)}.")
    finish()
  }

  private fun toast(message: String) {
    Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
  }

  /** Colours the code: correct prefix in accent, wrong characters in red. */
  private fun render(typed: String) {
    var correct = 0
    while (correct < typed.length && correct < code.length && typed[correct] == code[correct]) {
      correct++
    }
    val wrongEnd = minOf(typed.length, code.length)
    val styled = SpannableString(code)
    // Zero-length EXCLUSIVE_EXCLUSIVE spans throw, so only add non-empty ranges.
    if (correct > 0) {
      styled.setSpan(ForegroundColorSpan(Palette.accent), 0, correct, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    if (wrongEnd > correct) {
      styled.setSpan(ForegroundColorSpan(Palette.error), correct, wrongEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    messageView.text = when {
      rejected -> ONE_AT_A_TIME
      wrongEnd > correct -> "Fix the red characters with backspace."
      else -> ""
    }
    codeView.text = styled
    progressView.text = "$correct / $LENGTH correct"
  }

  private fun buildLayout(): View {
    val column = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(24), dp(32), dp(24), dp(32))
    }
    fun add(view: View, topMarginDp: Int) {
      val params = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
      )
      params.topMargin = dp(topMarginDp)
      column.addView(view, params)
    }

    val title = when {
      ruleKey == Rules.ADULT && challengeMode == MODE_REMOVE -> "Turn off the adult filter"
      challengeMode == MODE_REMOVE -> "Unblock ${Rules.describe(this, ruleKey)}"
      else -> "Unlock ${Rules.describe(this, ruleKey)}"
    }
    add(label(title, 26f, Palette.text, bold = true), 0)
    add(
      label(
        "Type the characters below exactly, one at a time. Leaving this screen counts as a " +
          "failed attempt and starts a 5-minute cooldown.",
        16f,
        Palette.textSecondary
      ),
      12
    )

    timerView = label(formatRemaining(TIME_LIMIT_MS), 40f, Palette.accent, bold = true)
    add(timerView, 24)

    codeView = label(code, 20f, Palette.text).apply {
      typeface = Typeface.MONOSPACE
      letterSpacing = 0.08f
      background = rounded(Palette.surface)
      setPadding(dp(16), dp(16), dp(16), dp(16))
    }
    add(codeView, 16)

    progressView = label("", 15f, Palette.textSecondary)
    add(progressView, 12)

    input = EditText(this).apply {
      // VISIBLE_PASSWORD + NO_SUGGESTIONS turns off autocorrect, suggestions and swipe typing.
      inputType = InputType.TYPE_CLASS_TEXT or
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
        InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
      imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
        EditorInfo.IME_FLAG_NO_EXTRACT_UI or
        EditorInfo.IME_FLAG_NO_FULLSCREEN
      filters = arrayOf<InputFilter>(oneCharacterAtATime, InputFilter.LengthFilter(LENGTH))
      typeface = Typeface.MONOSPACE
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
      setTextColor(Palette.text)
      setHintTextColor(Palette.textSecondary)
      hint = "Start typing"
      background = rounded(Palette.surface)
      minHeight = dp(56)
      setPadding(dp(16), dp(12), dp(16), dp(12))
      isLongClickable = false
      customSelectionActionModeCallback = noMenu
      customInsertionActionModeCallback = noMenu
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Drops pasted or dropped content before it reaches the field.
        setOnReceiveContentListener(arrayOf("text/*")) { _, _ -> null }
      }
      addTextChangedListener(watcher)
    }
    add(input, 16)

    messageView = label("", 15f, Palette.error)
    add(messageView, 8)

    add(button("Give up", primary = false) { fail("You gave up.") }, 24)

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      addView(column)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      // Edge-to-edge: pad for the status bar, navigation bar and keyboard ourselves.
      window.setDecorFitsSystemWindows(false)
      scroll.setOnApplyWindowInsetsListener { view, insets ->
        val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
        view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
        WindowInsets.CONSUMED
      }
    }
    return scroll
  }
}
