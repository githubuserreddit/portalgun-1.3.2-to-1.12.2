package portalgun.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import portalgun.ModSounds;
import portalgun.PortalGunMod;
import portalgun.entity.EntityPortalBall;

/** Aerial Faith Plate: launches whatever is standing on it in the direction it faces. */
public class BlockAerialFaithPlate extends Block {
    private static final AxisAlignedBB AABB = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.125D, 1.0D);
    private static final double HORIZONTAL = 0.7D;
    private static final double VERTICAL = 1.0D;

    public BlockAerialFaithPlate() {
        super(Material.IRON);
        setRegistryName(PortalGunMod.MODID, "aerial_faith_plate");
        setTranslationKey(PortalGunMod.MODID + ".aerial_faith_plate");
        setCreativeTab(PortalGunMod.TAB);
        setHardness(1.5F);
        setResistance(10.0F);
        setSoundType(SoundType.METAL);
        setDefaultState(this.blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, new net.minecraft.block.properties.IProperty[] {BlockHorizontal.FACING});
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.byHorizontalIndex(meta & 3));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BlockHorizontal.FACING).getHorizontalIndex();
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing());
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (world.isRemote || entity instanceof EntityPortalBall || !entity.onGround) {
            return;
        }
        EnumFacing f = state.getValue(BlockHorizontal.FACING);
        double mx = f.getDirectionVec().getX() * HORIZONTAL;
        double mz = f.getDirectionVec().getZ() * HORIZONTAL;
        entity.motionX = mx;
        entity.motionY = VERTICAL;
        entity.motionZ = mz;
        entity.onGround = false;
        entity.fallDistance = 0.0F;
        entity.velocityChanged = true;
        if (entity instanceof EntityPlayerMP) {
            ((EntityPlayerMP) entity).connection.sendPacket(new SPacketEntityVelocity(entity.getEntityId(), mx, VERTICAL, mz));
        }
        world.playSound(null, pos, ModSounds.AFP_LAUNCH, SoundCategory.BLOCKS, 0.8F, 1.0F);
    }
}
