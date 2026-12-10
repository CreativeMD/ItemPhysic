package team.creative.itemphysic.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import team.creative.itemphysic.ItemPhysic;
import team.creative.itemphysic.common.CommonPhysic;
import team.creative.itemphysic.common.ItemEntityExtender;
import team.creative.itemphysic.server.ItemPhysicServer;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin extends Entity implements ItemEntityExtender {
    
    @Shadow
    public int health;
    
    @Unique
    private boolean swim;
    
    @Unique
    private boolean burn;
    
    @Unique
    private Fluid fluid;
    
    private ItemEntityMixin(EntityType<?> p_19870_, Level p_19871_) {
        super(p_19870_, p_19871_);
    }
    
    @Inject(at = @At("HEAD"), method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", cancellable = true)
    public void hurtInject(DamageSource source, float amount, CallbackInfoReturnable<Boolean> callback) {
        if (!ItemPhysicServer.hurt((ItemEntity) (Object) this, source, amount))
            callback.setReturnValue(false);
    }
    
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        return ItemPhysicServer.interact((ItemEntity) (Object) this, player, hand);
    }
    
    @Override
    protected void checkFallDamage(boolean onGround, BlockState onState, BlockPos pos) {
        var item = (ItemEntity) (Object) this;
        if (onGround && item.fallDistance > 0.0F && ItemPhysic.CONFIG.general.fallSounds)
            item.playSound(SoundEvents.WOOL.fallSound().get(), Math.min(1F, (float) item.fallDistance / 10F), (float) Math.random() * 1F + 1);
        super.checkFallDamage(onGround, onState, pos);
    }
    
    @Override
    public @Nullable AABB getFluidInteractionBox() {
        var bb = super.getFluidInteractionBox();
        if (canSwim())
            bb = bb.inflate(0.3);
        return bb;
    }
    
    @Override
    public void lavaHurt() {
        if (!this.fireImmune()) {
            if (this.level() instanceof ServerLevel serverlevel) {
                if (hurtServer(serverlevel, this.damageSources().lava(), 4.0F))
                    serverlevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_BURN, this.getSoundSource(), 0.4F, 2.0F + this.random
                            .nextFloat() * 0.4F);
            } else
                for (int i = 0; i < 100; i++)
                    level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), (random.nextFloat() * 0.1) - 0.05, 0.2 * random.nextDouble(), (random
                            .nextFloat() * 0.1) - 0.05);
        }
    }
    
    @Inject(method = "playerTouch(Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"), cancellable = true, require = 1)
    public void playerTouchInject(Player player, CallbackInfo info) {
        if (ItemPhysicServer.playerTouch((ItemEntity) (Object) this, player))
            info.cancel();
    }
    
    @Inject(method = "fireImmune()Z", at = @At("HEAD"), cancellable = true, require = 1)
    public void fireImmuneInject(CallbackInfoReturnable<Boolean> info) {
        if (CommonPhysic.fireImmune((ItemEntity) (Object) this))
            info.setReturnValue(true);
    }
    
    /** used for neoforge */
    @Redirect(method = "tick()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;getMaxHeightFluid()Lnet/minecraft/world/level/material/Fluid;"))
    public Fluid getMaxHeightFluidRedirect(ItemEntity entity) {
        CommonPhysic.updatePre((ItemEntity) (Object) this, random);
        return Fluids.EMPTY;
    }
    
    /** used for fabric */
    @Redirect(method = "tick()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;isInWater()Z"))
    public boolean isInWaterRedirect(ItemEntity entity) {
        CommonPhysic.updatePre((ItemEntity) (Object) this, random);
        return false;
    }
    
    /** used for fabric */
    @Redirect(method = "tick()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;isInLava()Z"))
    public boolean isInLavaRedirect(ItemEntity entity) {
        return false;
    }
    
    @Redirect(method = "tick()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;applyGravity()V"), require = 1)
    public void isNoGravityRedirect(ItemEntity entity) {}
    
    @Inject(method = "tick()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V", ordinal = 0),
            require = 1)
    public void update(CallbackInfo info) {
        CommonPhysic.update((ItemEntity) (Object) this);
    }
    
    @Redirect(method = "tick()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"),
            require = 2)
    public void setDeltaMovementRedirect(ItemEntity entity, Vec3 vec) {}
    
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        swim = ItemPhysic.CONFIG.general.swimmingItems.canPass(level(), ((ItemEntity) (Entity) this).getItem());
        burn = ItemPhysic.CONFIG.general.burningItems.canPass(level(), ((ItemEntity) (Entity) this).getItem());
    }
    
    @Override
    public boolean canBurn() {
        return burn;
    }
    
    @Override
    public boolean canSwim() {
        return swim;
    }
    
    @Override
    public Fluid getFluid() {
        return fluid;
    }
    
    @Override
    public void setFluid(Fluid fluid) {
        this.fluid = fluid;
    }
}
