package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.MessageContent
import mystery.game.backend.cases.cases.domain.ObjectKey
import mystery.game.backend.cases.cases.domain.PhoneAction
import mystery.game.backend.cases.cases.domain.Sender

object PhoneActionMother {
    fun textMessage(
        sender: Sender = SenderMother.known(),
        content: MessageContent = MessageContent.Text(MessageTextMother.random()),
    ): PhoneAction.Message = PhoneAction.Message(sender, content)

    fun call(
        caller: Sender = SenderMother.known(),
        recording: ObjectKey = ObjectKeyMother.random(),
    ): PhoneAction.Call = PhoneAction.Call(caller, recording)
}
