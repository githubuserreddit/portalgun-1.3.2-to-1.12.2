package portalgun.client;

import net.minecraft.client.particle.Particle;
import net.minecraft.world.World;

/** The coloured dots shown where a portal ball hits something that cannot hold a portal. Port of EntityPortalModFX. */
public class ParticlePortal extends Particle {
    public ParticlePortal(World world, double x, double y, double z, int colour) {
        super(world, x, y, z, 0.0D, 0.0D, 0.0D);
        double dx = 0.1D;
        this.motionX = (Math.random() - Math.random()) * dx;
        this.motionY = (Math.random() - Math.random()) * 0.75D + 0.1D;
        this.motionZ = (Math.random() - Math.random()) * dx;
        float k = 0.5F * 1.7F;
        this.particleRed = Math.min(1.0F, (colour >> 16 & 0xFF) / 255.0F * k);
        this.particleGreen = Math.min(1.0F, (colour >> 8 & 0xFF) / 255.0F * k);
        this.particleBlue = Math.min(1.0F, (colour & 0xFF) / 255.0F * k);
        this.particleScale *= 1.2F;
        this.setParticleTextureIndex((int) (Math.random() * 4.0D));
        this.setSize(0.01F, 0.01F);
        this.particleGravity = 0.06F;
        this.particleMaxAge = (int) (12.0D / (Math.random() * 0.8D + 0.2D));
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        return 15728880; // glows
    }

    @Override
    public void onUpdate() {
        this.prevPosX = this.posX;
        this.prevPosY = this.posY;
        this.prevPosZ = this.posZ;
        this.motionY -= this.particleGravity;
        this.move(this.motionX, this.motionY, this.motionZ);
        this.motionX *= 0.98D;
        this.motionY *= 0.98D;
        this.motionZ *= 0.98D;
        if (this.particleAge++ >= this.particleMaxAge) {
            this.setExpired();
        }
        if (this.onGround) {
            if (Math.random() < 0.5D) {
                this.setExpired();
            }
            this.motionX *= 0.7D;
            this.motionZ *= 0.7D;
        }
    }
}
