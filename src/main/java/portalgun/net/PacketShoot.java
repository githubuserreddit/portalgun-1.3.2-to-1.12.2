package portalgun.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import portalgun.PortalGun;
import portalgun.Settings;

/** Client -> server. action 1 = shoot blue, 2 = shoot orange, 3 = reset portals. */
public class PacketShoot implements IMessage {
    public int action;

    public PacketShoot() {
    }

    public PacketShoot(int action) {
        this.action = action;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.action = buf.readByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(this.action);
    }

    public static class Handler implements IMessageHandler<PacketShoot, IMessage> {
        @Override
        public IMessage onMessage(final PacketShoot message, final MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    if (message.action == 1 || message.action == 2) {
                        PortalGun.shoot(player, message.action);
                    } else if (message.action == 3 && Settings.canResetKeyBeUsed == 1) {
                        PortalGun.resetPortals(player);
                    }
                }
            });
            return null;
        }
    }
}
