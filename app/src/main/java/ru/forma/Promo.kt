package ru.forma

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
internal fun PromoEntry(game:Game,save:(Game)->Unit) {
    var visible by remember { mutableStateOf(false) }
    val cue=LocalCue.current
    if(!visible) OutlinedButton({ visible=true },Modifier.fillMaxWidth(),shape=round) { Text("Ввести промокод") }
    if(!visible) return
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var reward by remember { mutableLongStateOf(0L) }
    val focus=LocalFocusManager.current
    fun submit() {
        if(reward!=0L || input.isBlank()) return
        val next=game.applyPromo(input)
        if(next===game) {
            error=if(input.trim().lowercase() in game.progress.claimedPromos)
                "Промокод уже использован" else "Промокод не найден"
            return
        }
        reward=next.balance-game.balance
        save(next)
        focus.clearFocus()
        cue(7)
    }
    Column(Modifier.fillMaxWidth().background(panel,round).padding(14.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if(reward>0) {
            Text("Бонус получен",color=foreground)
            Text("Начислено +${credits(reward)}",color=gold)
            TextButton({ visible=false },Modifier.align(Alignment.End)) { Text("Готово") }
        } else {
            OutlinedTextField(
                value=input,onValueChange={ input=it.take(64);error=null },
                modifier=Modifier.fillMaxWidth(),singleLine=true,
                label={ Text("Код") },isError=error!=null,
                supportingText={ Text(error ?: "Каждый код можно активировать один раз.") },
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Ascii,imeAction=ImeAction.Done),
                keyboardActions=KeyboardActions(onDone={ submit() })
            )
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                TextButton({visible=false}) { Text("Отмена") }
                Button({submit()},enabled=input.isNotBlank(),colors=actionColors(gold)) { Text("Активировать") }
            }
        }
    }
}
