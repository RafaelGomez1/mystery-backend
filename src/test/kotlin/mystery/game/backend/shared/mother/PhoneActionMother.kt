package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.MessageContent
import mystery.game.backend.shared.casecontent.ObjectKey
import mystery.game.backend.shared.casecontent.PhoneAction
import mystery.game.backend.shared.casecontent.Sender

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
