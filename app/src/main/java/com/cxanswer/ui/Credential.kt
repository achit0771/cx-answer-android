package com.cxanswer.ui

import android.content.Context
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.widget.EditText
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged

/** Guard the editor boundary before an IME request becomes an edit command.
 * Some keyboards use key events, others call deleteSurroundingText directly.
 */
internal class CredentialEditText(context: Context) : EditText(context) {
    init {
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        isSaveEnabled = false
        isSaveFromParentEnabled = false
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        background = null
        setPadding(0, 0, 0, 0)
        textSize = 16f
    }

    private fun ignoreDelete(event: KeyEvent): Boolean =
        (event.keyCode == KeyEvent.KEYCODE_DEL || event.keyCode == KeyEvent.KEYCODE_FORWARD_DEL) &&
            length() == 0

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        ignoreDelete(event) || super.dispatchKeyEvent(event)

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val base = super.onCreateInputConnection(outAttrs) ?: return null
        return object : InputConnectionWrapper(base, false) {
            private fun noOp(before: Int, after: Int) =
                before < 0 || after < 0 || this@CredentialEditText.length() == 0

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean =
                noOp(beforeLength, afterLength) || super.deleteSurroundingText(beforeLength, afterLength)

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean =
                noOp(beforeLength, afterLength) ||
                    super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)

            override fun sendKeyEvent(event: KeyEvent): Boolean =
                ignoreDelete(event) || super.sendKeyEvent(event)
        }
    }
}

@Composable
internal fun Credential(label: String, value: String, onChange: (String) -> Unit) {
    val changed by rememberUpdatedState(onChange)
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val outline = if (focused) colors.primary else colors.outline
    AndroidView(
        modifier = Modifier.fillMaxWidth()
            .border(if (focused) 2.dp else 1.dp, outline, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 16.dp).heightIn(min = 56.dp),
        factory = { context ->
            CredentialEditText(context).apply {
                onFocusChangeListener = View.OnFocusChangeListener { _, active -> focused = active }
                doAfterTextChanged { changed(it.toString()) }
            }
        },
        update = { field ->
            field.hint = label
            field.setHintTextColor(colors.onSurfaceVariant.toArgb())
            field.setTextColor(colors.onSurface.toArgb())
            if (field.text.toString() != value) {
                field.setText(value)
                field.setSelection(field.length())
            }
        },
    )
}
