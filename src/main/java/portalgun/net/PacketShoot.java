package portalgun.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import portalgun.PortalLogic;
import portalgun.item.ItemPortalGun;

/** Client -> server: the player pressed the "shoot" button. color 0 = blue, 1 = orange. */
public class PacketShoot implements IMessage {
    public int color;

    public PacketShoot() {
    }

    public PacketShoot(int color) {
        this.color = color;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.color = buf.readByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(this.color);
    }

    public static class Handler implements IMessageHandler<PacketShoot, IMessage> {
        @Override
        public IMessage onMessage(final PacketShoot message, final MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    ItemStack held = player.getHeldItemMainhand();
                    if (!held.isEmpty() && held.getItem() instanceof ItemPortalGun) {
                        PortalLogic.shoot(player, message.color == 0 ? 0 : 1);
                    }
                }
            });
            return null;
        }
    }
}
