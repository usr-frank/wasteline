package com.wasteline.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wasteline.WastelineMod;
import com.wasteline.vehicle.Car;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Renders the car: a blocky body, cabin and four wheels that turn as it drives. */
public class CarRenderer extends EntityRenderer<Car, CarRenderer.State> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(WastelineMod.id("car"), "main");
    private static final Identifier TEXTURE = WastelineMod.id("textures/entity/car.png");

    private final Model model;

    public CarRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.model = new Model(ctx.bakeLayer(LAYER));
        this.shadowRadius = 1.2f;
    }

    public static final class State extends EntityRenderState {
        public float yRot;
        public float wheelSpin;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Car car, State state, float partialTicks) {
        super.extractRenderState(car, state, partialTicks);
        state.yRot = car.getYRot(partialTicks);
        state.wheelSpin = car.wheelSpin(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180f - state.yRot));
        pose.scale(-1f, -1f, 1f);
        pose.translate(0f, -1.501f, 0f);
        collector.submitModel(model, state, pose, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** Model space: y grows downward, the ground is at y = 24, the front faces -z. */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("chassis", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-14f, 14f, -24f, 28f, 6f, 48f), PartPose.ZERO);
        root.addOrReplaceChild("cabin", CubeListBuilder.create().texOffs(0, 64)
                .addBox(-12f, 0f, -8f, 24f, 14f, 22f), PartPose.ZERO);
        float[][] wheels = {{-16f, -15f}, {12f, -15f}, {-16f, 15f}, {12f, 15f}};
        String[] names = {"wheel_front_left", "wheel_front_right", "wheel_back_left", "wheel_back_right"};
        for (int i = 0; i < 4; i++) {
            root.addOrReplaceChild(names[i], CubeListBuilder.create().texOffs(160, 0)
                    .addBox(0f, -4f, -4f, 4f, 8f, 8f), PartPose.offset(wheels[i][0], 20f, wheels[i][1]));
        }
        return LayerDefinition.create(mesh, 256, 128);
    }

    static final class Model extends EntityModel<State> {
        private final ModelPart[] wheels;

        Model(ModelPart root) {
            super(root);
            wheels = new ModelPart[] {root.getChild("wheel_front_left"), root.getChild("wheel_front_right"),
                    root.getChild("wheel_back_left"), root.getChild("wheel_back_right")};
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            for (ModelPart w : wheels) {
                w.xRot = -state.wheelSpin;
            }
        }
    }
}
