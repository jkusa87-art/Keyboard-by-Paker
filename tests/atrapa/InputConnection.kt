package android.view.inputmethod
interface InputConnection { fun getTextBeforeCursor(n: Int, f: Int): CharSequence?; fun commitText(s: CharSequence, p: Int): Boolean; fun setComposingText(s: CharSequence, p: Int): Boolean; fun finishComposingText(): Boolean; fun deleteSurroundingText(a: Int, b: Int): Boolean; fun beginBatchEdit(): Boolean; fun endBatchEdit(): Boolean }
