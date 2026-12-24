package com.sixmonthslater.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import com.sixmonthslater.entity.Player;
import com.sixmonthslater.entity.Zombie;
import com.sixmonthslater.items.ItemType;

/**
 * Renders articulated 3D humanoid models for both the Player and Zombies
 * inside the 2D isometric world using an orthographic 3D camera.
 */
public class Humanoid3DRenderer implements Disposable {
    private final Environment environment;
    private final Model unitBoxModel;

    // Reusable instances for each body part (color & transform updated per draw)
    private final ModelInstance torsoInst;
    private final ModelInstance headInst;
    private final ModelInstance hairInst;
    private final ModelInstance leftArmInst;
    private final ModelInstance rightArmInst;
    private final ModelInstance leftLegInst;
    private final ModelInstance rightLegInst;
    private final ModelInstance backpackInst;
    private final ModelInstance weaponInst;
    private final ModelInstance weaponHeadInst;

    private final Matrix4 rootMat = new Matrix4();
    private final Matrix4 partMat = new Matrix4();
    private final Matrix4 armMat = new Matrix4();
    private final Color tmpColor = new Color();

    // Player palette
    private final Color playerSkin = new Color(0.88f, 0.72f, 0.60f, 1f);
    private final Color playerJacket = new Color(0.24f, 0.36f, 0.48f, 1f);
    private final Color leatherJacketColor = new Color(0.32f, 0.20f, 0.13f, 1f);
    private final Color playerPants = new Color(0.22f, 0.24f, 0.28f, 1f);
    private final Color playerHair = new Color(0.20f, 0.14f, 0.10f, 1f);
    private final Color playerPack = new Color(0.42f, 0.34f, 0.22f, 1f);
    private final Color largePackColor = new Color(0.24f, 0.38f, 0.25f, 1f);
    private final Color batColor = new Color(0.68f, 0.50f, 0.30f, 1f);
    private final Color crowbarColor = new Color(0.72f, 0.18f, 0.16f, 1f);
    private final Color axeHeadColor = new Color(0.78f, 0.20f, 0.18f, 1f);
    private final Color steelColor = new Color(0.74f, 0.78f, 0.82f, 1f);
    private final Color panColor = new Color(0.18f, 0.19f, 0.21f, 1f);

    public Humanoid3DRenderer() {
        environment = new Environment();
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight, 0.56f, 0.58f, 0.62f, 1f));
        environment.add(new DirectionalLight().set(0.85f, 0.83f, 0.76f, -0.55f, -0.80f, -0.35f));
        environment.add(new DirectionalLight().set(0.25f, 0.28f, 0.36f, 0.65f, -0.35f, 0.65f));

        ModelBuilder mb = new ModelBuilder();
        long attrs = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal;
        unitBoxModel = mb.createBox(1f, 1f, 1f, new Material(ColorAttribute.createDiffuse(Color.WHITE)), attrs);

        torsoInst = makeInstance();
        headInst = makeInstance();
        hairInst = makeInstance();
        leftArmInst = makeInstance();
        rightArmInst = makeInstance();
        leftLegInst = makeInstance();
        rightLegInst = makeInstance();
        backpackInst = makeInstance();
        weaponInst = makeInstance();
        weaponHeadInst = makeInstance();
    }

    private ModelInstance makeInstance() {
        ModelInstance inst = new ModelInstance(unitBoxModel);
        inst.materials.get(0).set(new BlendingAttribute(true, 1f));
        return inst;
    }

    private void setPartStyle(ModelInstance inst, Color baseColor, float hurtFlash, float alpha) {
        tmpColor.set(baseColor);
        if (hurtFlash > 0f) {
            float f = MathUtils.clamp(hurtFlash * 3.2f, 0f, 0.8f);
            tmpColor.lerp(Color.FIREBRICK, f);
        }
        Material mat = inst.materials.get(0);
        ColorAttribute ca = (ColorAttribute) mat.get(ColorAttribute.Diffuse);
        ca.color.set(tmpColor);

        BlendingAttribute ba = (BlendingAttribute) mat.get(BlendingAttribute.Type);
        if (ba != null) {
            ba.blended = alpha < 0.99f;
            ba.opacity = alpha;
        }
    }

    public void renderPlayer(ModelBatch batch, Player player) {
        float yawDeg = (MathUtils.HALF_PI - player.facingAngle) * MathUtils.radiansToDegrees;
        float bob = Math.abs(MathUtils.sin(player.animTime)) * 0.045f * player.moveSpeedRatio;
        float crouchOffset = player.sneaking ? -0.14f : 0f;
        float leanPitch = player.sneaking ? 18f : (player.sprinting ? 14f : (player.aiming ? 6f : 0f));

        float prone = player.alive ? 0f : 1f;
        rootMat.idt()
                .translate(player.pos.x, prone * 0.14f + (1f - prone) * (bob + crouchOffset), player.pos.y)
                .rotate(0f, 1f, 0f, yawDeg)
                .rotate(1f, 0f, 0f, -88f * prone);

        float stride = MathUtils.sin(player.animTime) * 34f * player.moveSpeedRatio * (1f - prone);

        // Legs
        setPartStyle(leftLegInst, playerPants, player.hurtFlash * 0.4f, 1f);
        partMat.set(rootMat).translate(0.11f, 0.56f, 0f).rotate(1f, 0f, 0f, stride).translate(0f, -0.28f, 0f).scale(0.15f, 0.56f, 0.16f);
        leftLegInst.transform.set(partMat);
        batch.render(leftLegInst, environment);

        setPartStyle(rightLegInst, playerPants, player.hurtFlash * 0.4f, 1f);
        partMat.set(rootMat).translate(-0.11f, 0.56f, 0f).rotate(1f, 0f, 0f, -stride).translate(0f, -0.28f, 0f).scale(0.15f, 0.56f, 0.16f);
        rightLegInst.transform.set(partMat);
        batch.render(rightLegInst, environment);

        // Upper body root (with torso lean)
        Matrix4 upperRoot = new Matrix4(rootMat).translate(0f, 0.56f, 0f).rotate(1f, 0f, 0f, leanPitch);

        Color activeJacket = player.inventory.hasLeatherJacket ? leatherJacketColor : playerJacket;

        // Torso
        setPartStyle(torsoInst, activeJacket, player.hurtFlash, 1f);
        partMat.set(upperRoot).translate(0f, 0.27f, 0f).scale(0.40f, 0.52f, 0.22f);
        torsoInst.transform.set(partMat);
        batch.render(torsoInst, environment);

        // 3D Backpack on back (-Z): hidden when player has NO backpack (backpackTier == 0)
        if (player.inventory.backpackTier > 0) {
            boolean isHiking = player.inventory.backpackTier >= 2;
            Color activePack = isHiking ? largePackColor : playerPack;
            float packScale = isHiking ? 1.24f : 0.94f;
            setPartStyle(backpackInst, activePack, player.hurtFlash * 0.3f, 1f);
            partMat.set(upperRoot).translate(0f, 0.29f, -0.17f - (packScale - 1f) * 0.08f)
                    .scale(0.30f * packScale, 0.38f * packScale, 0.14f * packScale);
            backpackInst.transform.set(partMat);
            batch.render(backpackInst, environment);
        }

        // Head & hair
        setPartStyle(headInst, playerSkin, player.hurtFlash, 1f);
        partMat.set(upperRoot).translate(0f, 0.67f, 0.02f).scale(0.26f, 0.26f, 0.26f);
        headInst.transform.set(partMat);
        batch.render(headInst, environment);

        setPartStyle(hairInst, playerHair, 0f, 1f);
        partMat.set(upperRoot).translate(0f, 0.78f, 0.0f).scale(0.28f, 0.09f, 0.28f);
        hairInst.transform.set(partMat);
        batch.render(hairInst, environment);

        // Arm animation poses (normal walk vs aiming vs melee swing vs shove)
        float leftArmPitch = -stride * 0.75f;
        float rightArmPitch = stride * 0.75f;
        float rightArmYaw = 0f;
        float leftArmYaw = 0f;

        if (player.shoveTimer > 0f) {
            float p = 1f - (player.shoveTimer / player.shoveDuration);
            float thrust = MathUtils.sin(p * MathUtils.PI);
            leftArmPitch = -82f * thrust;
            rightArmPitch = -82f * thrust;
        } else if (player.swingTimer > 0f) {
            float p = 1f - (player.swingTimer / player.swingDuration);
            // Wind back then whip across front
            if (p < 0.28f) {
                float w = p / 0.28f;
                rightArmPitch = MathUtils.lerp(-50f, -95f, w);
                rightArmYaw = MathUtils.lerp(0f, -55f, w);
            } else {
                float s = (p - 0.28f) / 0.72f;
                rightArmPitch = MathUtils.lerp(-95f, -55f, s);
                rightArmYaw = MathUtils.lerp(-55f, 82f, Math.min(1f, s * 1.4f));
            }
            leftArmPitch = -42f;
            leftArmYaw = 18f;
        } else if (player.aiming) {
            rightArmPitch = -68f;
            rightArmYaw = -22f;
            leftArmPitch = -52f;
            leftArmYaw = 24f;
        }

        // Left arm
        setPartStyle(leftArmInst, activeJacket, player.hurtFlash, 1f);
        partMat.set(upperRoot)
                .translate(0.27f, 0.48f, 0f)
                .rotate(0f, 1f, 0f, leftArmYaw)
                .rotate(1f, 0f, 0f, leftArmPitch)
                .translate(0f, -0.22f, 0f)
                .scale(0.13f, 0.46f, 0.13f);
        leftArmInst.transform.set(partMat);
        batch.render(leftArmInst, environment);

        // Right arm + 3D Equipped Weapon
        setPartStyle(rightArmInst, activeJacket, player.hurtFlash, 1f);
        armMat.set(upperRoot)
                .translate(-0.27f, 0.48f, 0f)
                .rotate(0f, 1f, 0f, rightArmYaw)
                .rotate(1f, 0f, 0f, rightArmPitch);

        partMat.set(armMat).translate(0f, -0.22f, 0f).scale(0.13f, 0.46f, 0.13f);
        rightArmInst.transform.set(partMat);
        batch.render(rightArmInst, environment);

        // 3D Equipped Weapon attached to right hand (positive X rotation points +Y forward toward +Z)
        ItemType weapon = player.inventory.equippedWeapon;
        if (weapon != null) {
            renderEquippedWeapon(batch, weapon);
        }
    }

    private void renderEquippedWeapon(ModelBatch batch, ItemType weapon) {
        switch (weapon) {
            case KITCHEN_KNIFE:
                setPartStyle(weaponInst, steelColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.18f, 0f)
                        .scale(0.03f, 0.38f, 0.06f);
                weaponInst.transform.set(partMat);
                batch.render(weaponInst, environment);
                break;

            case FRYING_PAN:
                setPartStyle(weaponInst, panColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.18f, 0f)
                        .scale(0.05f, 0.36f, 0.05f);
                weaponInst.transform.set(partMat);
                batch.render(weaponInst, environment);

                setPartStyle(weaponHeadInst, panColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.44f, 0f)
                        .scale(0.24f, 0.24f, 0.06f);
                weaponHeadInst.transform.set(partMat);
                batch.render(weaponHeadInst, environment);
                break;

            case CROWBAR:
                setPartStyle(weaponInst, crowbarColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.28f, 0f)
                        .scale(0.055f, 0.72f, 0.055f);
                weaponInst.transform.set(partMat);
                batch.render(weaponInst, environment);

                setPartStyle(weaponHeadInst, steelColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.62f, 0.07f)
                        .scale(0.055f, 0.08f, 0.18f);
                weaponHeadInst.transform.set(partMat);
                batch.render(weaponHeadInst, environment);
                break;

            case FIRE_AXE:
                setPartStyle(weaponInst, batColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.34f, 0f)
                        .scale(0.06f, 0.86f, 0.06f);
                weaponInst.transform.set(partMat);
                batch.render(weaponInst, environment);

                setPartStyle(weaponHeadInst, axeHeadColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.68f, 0.08f)
                        .scale(0.045f, 0.20f, 0.26f);
                weaponHeadInst.transform.set(partMat);
                batch.render(weaponHeadInst, environment);
                break;

            case LEAD_PIPE:
                setPartStyle(weaponInst, steelColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.28f, 0f)
                        .scale(0.065f, 0.72f, 0.065f);
                weaponInst.transform.set(partMat);
                batch.render(weaponInst, environment);
                break;

            case MACHETE:
                setPartStyle(weaponInst, panColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.06f, 0f)
                        .scale(0.045f, 0.18f, 0.06f);
                weaponInst.transform.set(partMat);
                batch.render(weaponInst, environment);

                setPartStyle(weaponHeadInst, steelColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.42f, 0.01f)
                        .scale(0.025f, 0.62f, 0.11f);
                weaponHeadInst.transform.set(partMat);
                batch.render(weaponHeadInst, environment);
                break;

            case SLEDGEHAMMER:
                setPartStyle(weaponInst, batColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.36f, 0f)
                        .scale(0.065f, 0.90f, 0.065f);
                weaponInst.transform.set(partMat);
                batch.render(weaponInst, environment);

                setPartStyle(weaponHeadInst, panColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.78f, 0f)
                        .scale(0.14f, 0.16f, 0.34f);
                weaponHeadInst.transform.set(partMat);
                batch.render(weaponHeadInst, environment);
                break;

            case BASEBALL_BAT:
            default:
                setPartStyle(weaponInst, batColor, 0f, 1f);
                partMat.set(armMat)
                        .translate(0f, -0.43f, 0.04f)
                        .rotate(1f, 0f, 0f, 82f)
                        .translate(0f, 0.28f, 0f)
                        .scale(0.075f, 0.74f, 0.075f);
                weaponInst.transform.set(partMat);
                batch.render(weaponInst, environment);
                break;
        }
    }

    public void renderZombie(ModelBatch batch, Zombie z) {
        if (z.visibilityAlpha <= 0.02f) return;

        float alpha = MathUtils.clamp(z.visibilityAlpha, 0f, 1f);
        float yawDeg = (MathUtils.HALF_PI - z.facingAngle) * MathUtils.radiansToDegrees;
        float moving = MathUtils.clamp(z.vel.len() / Math.max(0.1f, z.speed), 0f, 1f);
        float shambleBob = Math.abs(MathUtils.sin(z.animTime)) * 0.055f * moving;
        float shambleSway = MathUtils.sin(z.animTime * 0.5f) * 6.5f * moving;
        float prone = z.proneAmount;

        rootMat.idt()
                .translate(z.pos.x, prone * 0.14f + (1f - prone) * shambleBob, z.pos.y)
                .rotate(0f, 1f, 0f, yawDeg)
                .rotate(1f, 0f, 0f, -88f * prone)
                .rotate(0f, 0f, 1f, shambleSway * (1f - prone))
                .scale(1f, z.heightScale, 1f);

        float stride = MathUtils.sin(z.animTime) * 30f * moving * (1f - prone);

        // Legs
        setPartStyle(leftLegInst, z.pantsColor, z.hurtFlash * 0.5f, alpha);
        partMat.set(rootMat).translate(0.11f, 0.54f, 0f).rotate(1f, 0f, 0f, stride).translate(0f, -0.27f, 0f).scale(0.15f, 0.54f, 0.15f);
        leftLegInst.transform.set(partMat);
        batch.render(leftLegInst, environment);

        setPartStyle(rightLegInst, z.pantsColor, z.hurtFlash * 0.5f, alpha);
        partMat.set(rootMat).translate(-0.11f, 0.54f, 0f).rotate(1f, 0f, 0f, -stride).translate(0f, -0.27f, 0f).scale(0.15f, 0.54f, 0.15f);
        rightLegInst.transform.set(partMat);
        batch.render(rightLegInst, environment);

        // Hunched torso
        float hunch = (z.state == Zombie.State.CHASE || z.state == Zombie.State.ATTACK_WINDUP) ? 20f : 11f;
        Matrix4 upperRoot = new Matrix4(rootMat).translate(0f, 0.54f, 0f).rotate(1f, 0f, 0f, hunch * (1f - prone));

        setPartStyle(torsoInst, z.shirtColor, z.hurtFlash, alpha);
        partMat.set(upperRoot).translate(0f, 0.26f, 0f).scale(0.39f, 0.50f, 0.21f);
        torsoInst.transform.set(partMat);
        batch.render(torsoInst, environment);

        // Head & hair
        setPartStyle(headInst, z.skinColor, z.hurtFlash, alpha);
        partMat.set(upperRoot).translate(0f, 0.65f, 0.04f).scale(0.25f, 0.25f, 0.25f);
        headInst.transform.set(partMat);
        batch.render(headInst, environment);

        setPartStyle(hairInst, z.hairColor, 0f, alpha);
        partMat.set(upperRoot).translate(0f, 0.76f, 0.02f).scale(0.27f, 0.08f, 0.27f);
        hairInst.transform.set(partMat);
        batch.render(hairInst, environment);

        // Zombie arms: outstretched when chasing, lunging high during attack windup
        float armPitch;
        if (z.state == Zombie.State.ATTACK_WINDUP) {
            armPitch = -115f;
        } else if (z.state == Zombie.State.CHASE || z.state == Zombie.State.INVESTIGATE) {
            armPitch = -78f + MathUtils.sin(z.animTime * 1.3f) * 10f;
        } else if (z.state == Zombie.State.STAGGERED) {
            armPitch = -35f;
        } else {
            armPitch = -22f + MathUtils.sin(z.animTime) * 12f;
        }

        setPartStyle(leftArmInst, z.shirtColor, z.hurtFlash, alpha);
        partMat.set(upperRoot)
                .translate(0.26f, 0.46f, 0f)
                .rotate(1f, 0f, 0f, armPitch * (1f - prone))
                .translate(0f, -0.22f, 0f)
                .scale(0.12f, 0.45f, 0.12f);
        leftArmInst.transform.set(partMat);
        batch.render(leftArmInst, environment);

        setPartStyle(rightArmInst, z.shirtColor, z.hurtFlash, alpha);
        partMat.set(upperRoot)
                .translate(-0.26f, 0.46f, 0f)
                .rotate(1f, 0f, 0f, (armPitch + 8f) * (1f - prone))
                .translate(0f, -0.22f, 0f)
                .scale(0.12f, 0.45f, 0.12f);
        rightArmInst.transform.set(partMat);
        batch.render(rightArmInst, environment);
    }

    @Override
    public void dispose() {
        unitBoxModel.dispose();
    }
}
