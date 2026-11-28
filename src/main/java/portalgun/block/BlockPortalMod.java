package portalgun.block;

import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import portalgun.PortalGunMod;
import portalgun.Settings;
import portalgun.tileentity.TileEntityPortalMod;

/**
 * The invisible, non-solid block each half of a portal is made of. All behaviour lives in {@link TileEntityPortalMod}
 * and the client-side tile renderer. Port of the original BlockPortalMod.
 */
public class BlockPortalMod extends BlockContainer {
    private static final AxisAlignedBB EMPTY = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D);

    public BlockPortalMod() {
        super(Material.CIRCUITS);
        setRegistryName(PortalGunMod.MODID, "portal_mod");
        setTranslationKey(PortalGunMod.MODID + ".portal_mod");
        setLightLevel(0.75F);
        setHardness(0.5F);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEntityPortalMod();
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.INVISIBLE; // drawn by the tile renderer
    }

    @Nullable
    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return EMPTY;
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
    public boolean isPassable(IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items_AIR();
    }

    private static Item Items_AIR() {
        return net.minecraft.init.Items.AIR;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, net.minecraft.util.math.RayTraceResult target, World world, BlockPos pos,
                                  net.minecraft.entity.player.EntityPlayer player) {
        return ItemStack.EMPTY;
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        // a portal never drops anything
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityPortalMod) {
            TileEntityPortalMod tep = (TileEntityPortalMod) te;
            if (tep.setup) {
                tep.removal();
            }
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos fromPos) {
        if (world.isRemote) {
            return;
        }
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileEntityPortalMod)) {
            return;
        }
        TileEntityPortalMod tep = (TileEntityPortalMod) te;
        if (!tep.setup || tep.firstUpdate) {
            return;
        }
        // the other half has to be a portal block that still points back at us
        if (tep.tepPair != null && world.getBlockState(tep.tepPair.getPos()).getBlock() == this) {
            TileEntity te1 = world.getTileEntity(tep.tepPair.getPos());
            if (te1 != tep.tepPair) {
                tep.remove();
                return;
            }
        } else {
            tep.remove();
            return;
        }
        // the wall behind the portal has to stay
        boolean stillSupported;
        if (tep.set == 0) {
            stillSupported = world.getBlockState(pos.up()).isNormalCube();
        } else if (tep.set == 1) {
            stillSupported = world.getBlockState(pos.down()).isSideSolid(world, pos.down(), EnumFacing.UP);
        } else {
            stillSupported = canPlacePortalOn(world, pos, EnumFacing.byIndex(tep.sideOn));
        }
        if (!stillSupported) {
            tep.remove();
        }
    }

    @Override
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side) {
        return canPlacePortalOn(world, pos, side);
    }

    /**
     * Port of the original canPlaceBlockOnSide: may a portal block be placed at pos, on the wall behind it?
     * side = the face of the wall that was hit (so the wall is at pos.offset(side.getOpposite())).
     */
    public static boolean canPlacePortalOn(World world, BlockPos pos, EnumFacing side) {
        Material mat = world.getBlockState(pos).getMaterial();
        if (mat == Material.WATER || mat == Material.LAVA) {
            return false;
        }
        BlockPos wall = pos.offset(side.getOpposite());
        IBlockState ws = world.getBlockState(wall);
        Block wb = ws.getBlock();
        if (Settings.portalWhitelist == 0) {
            if (Settings.isInPortalList(ws)) {
                return false;
            }
        } else {
            return Settings.isInPortalList(ws) && (ws.isSideSolid(world, wall, side) || wb == Blocks.GLOWSTONE);
        }
        if (wb == Blocks.LEAVES || wb == Blocks.LEAVES2) {
            return false;
        }
        return ws.isSideSolid(world, wall, side) || wb == Blocks.GLOWSTONE;
    }
}
