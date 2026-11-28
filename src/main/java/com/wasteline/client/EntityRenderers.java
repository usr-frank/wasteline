package com.wasteline.client;

import com.wasteline.WastelineMod;
import com.wasteline.infected.InfectedKind;
import com.wasteline.registry.WastelineEntities;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.PolarBearRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.state.PolarBearRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Renderers. Infected use the vanilla humanoid (zombie) model with WASTELINE's own textures;
 * the brown bear uses the polar bear model. Original animated models come with the art pass.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID, value = Dist.CLIENT)
public final class EntityRenderers {
    private EntityRenderers() {
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        for (InfectedKind kind : InfectedKind.values()) {
            Identifier tex = WastelineMod.id("textures/entity/infected/" + kind.id() + ".png");
            event.registerEntityRenderer(WastelineEntities.infected(kind), ctx -> new InfectedRenderer(ctx, tex));
        }
        event.registerEntityRenderer(WastelineEntities.BROWN_BEAR.get(), BrownBearRenderer::new);
        event.registerEntityRenderer(WastelineEntities.CAR.get(), CarRenderer::new);
    }

    @SubscribeEvent
    static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CarRenderer.LAYER, CarRenderer::createLayer);
    }

    static final class InfectedRenderer extends ZombieRenderer {
        private final Identifier texture;

        InfectedRenderer(EntityRendererProvider.Context ctx, Identifier texture) {
            super(ctx);
            this.texture = texture;
        }

        @Override
        public Identifier getTextureLocation(ZombieRenderState state) {
            return texture;
        }

        // A body lying on the ground isn't tinted red the whole time it stays (only while dying).
        @Override
        public void extractRenderState(net.minecraft.world.entity.monster.zombie.Zombie entity, ZombieRenderState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            if (entity.deathTime > 20) {
                state.hasRedOverlay = false;
            }
        }
    }

    static final class BrownBearRenderer extends PolarBearRenderer {
        private static final Identifier TEXTURE = WastelineMod.id("textures/entity/brown_bear.png");

        BrownBearRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public Identifier getTextureLocation(PolarBearRenderState state) {
            return TEXTURE;
        }
    }
}
