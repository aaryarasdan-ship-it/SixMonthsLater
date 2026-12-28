package com.sixmonthslater.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import com.sixmonthslater.entity.Car;

/**
 * Renders drivable 3D vehicles (Sedan, Wagon, Pickup, SUV) in the same
 * synchronized isometric orthographic 3D space as the player and zombies.
 */
public class Car3DRenderer implements Disposable {
    private final Environment environment;
    private final Model unitBoxModel;

    private final ModelInstance chassisInst;
    private final ModelInstance cabinInst;
    private final ModelInstance glassInst;
    private final ModelInstance bumperFrontInst;
    private final ModelInstance bumperRearInst;
    private final ModelInstance[] wheels = new ModelInstance[4];
    private final ModelInstance[] headlights = new ModelInstance[2];
    private final ModelInstance[] taillights = new ModelInstance[2];

    private final Matrix4 rootMat = new Matrix4();
    private final Matrix4 partMat = new Matrix4();

    private final Color glassColor = new Color(0.18f, 0.25f, 0.32f, 1f);
    private final Color bumperColor = new Color(0.17f, 0.18f, 0.20f, 1f);
    private final Color tireColor = new Color(0.10f, 0.10f, 0.11f, 1f);
    private final Color headOnColor = new Color(1.00f, 0.96f, 0.72f, 1f);
    private final Color headOffColor = new Color(0.70f, 0.72f, 0.68f, 1f);
    private final Color tailBrakeColor = new Color(1.00f, 0.16f, 0.14f, 1f);
    private final Color tailDimColor = new Color(0.46f, 0.10f, 0.10f, 1f);
    private final Color roofShade = new Color();

    public Car3DRenderer() {
        environment = new Environment();
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight, 0.56f, 0.58f, 0.62f, 1f));
        environment.add(new DirectionalLight().set(0.86f, 0.84f, 0.78f, -0.55f, -0.80f, -0.35f));
        environment.add(new DirectionalLight().set(0.24f, 0.28f, 0.36f, 0.65f, -0.35f, 0.65f));

        ModelBuilder mb = new ModelBuilder();
        long attrs = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal;
        unitBoxModel = mb.createBox(1f, 1f, 1f, new Material(ColorAttribute.createDiffuse(Color.WHITE)), attrs);

        chassisInst = new ModelInstance(unitBoxModel);
        cabinInst = new ModelInstance(unitBoxModel);
        glassInst = new ModelInstance(unitBoxModel);
        bumperFrontInst = new ModelInstance(unitBoxModel);
        bumperRearInst = new ModelInstance(unitBoxModel);
        for (int i = 0; i < 4; i++) wheels[i] = new ModelInstance(unitBoxModel);
        for (int i = 0; i < 2; i++) headlights[i] = new ModelInstance(unitBoxModel);
        for (int i = 0; i < 2; i++) taillights[i] = new ModelInstance(unitBoxModel);
    }

    private void setColor(ModelInstance inst, Color c) {
        ColorAttribute ca = (ColorAttribute) inst.materials.get(0).get(ColorAttribute.Diffuse);
        ca.color.set(c);
    }

    public void renderCar(ModelBatch batch, Car car) {
        // Local +Z is forward, matching Humanoid3DRenderer yaw convention
        float yawDeg = (MathUtils.HALF_PI - car.heading) * MathUtils.radiansToDegrees;
        float len = car.style.length;
        float wid = car.style.width;
        float bodyH = car.style.bodyHeight;
        float cabH = car.style.cabinHeight;

        rootMat.idt()
                .translate(car.pos.x, 0.18f, car.pos.y)
                .rotate(0f, 1f, 0f, yawDeg)
                .rotate(1f, 0f, 0f, car.pitchTilt)
                .rotate(0f, 0f, 1f, car.rollTilt);

        // 1. Lower Chassis
        setColor(chassisInst, car.bodyColor);
        partMat.set(rootMat).translate(0f, bodyH * 0.5f, 0f).scale(wid, bodyH, len);
        chassisInst.transform.set(partMat);
        batch.render(chassisInst, environment);

        // 2. Cabin / Roof (shape varies by BodyStyle: Pickup has forward cab + open bed!)
        float cabLen;
        float cabZ;
        if (car.style == Car.BodyStyle.PICKUP) {
            cabLen = len * 0.42f;
            cabZ = len * 0.08f;
        } else if (car.style == Car.BodyStyle.SUV || car.style == Car.BodyStyle.WAGON) {
            cabLen = len * 0.64f;
            cabZ = -len * 0.09f;
        } else {
            cabLen = len * 0.50f;
            cabZ = -len * 0.04f;
        }

        roofShade.set(car.bodyColor).mul(1.08f);
        roofShade.a = 1f;
        setColor(cabinInst, roofShade);
        partMat.set(rootMat).translate(0f, bodyH + cabH * 0.5f, cabZ).scale(wid * 0.88f, cabH, cabLen);
        cabinInst.transform.set(partMat);
        batch.render(cabinInst, environment);

        // Tinted Windshield / Side Windows band
        setColor(glassInst, glassColor);
        partMat.set(rootMat).translate(0f, bodyH + cabH * 0.46f, cabZ).scale(wid * 0.90f, cabH * 0.68f, cabLen * 1.03f);
        glassInst.transform.set(partMat);
        batch.render(glassInst, environment);

        // 3. Front & Rear Bumpers
        setColor(bumperFrontInst, bumperColor);
        partMat.set(rootMat).translate(0f, bodyH * 0.25f, len * 0.50f + 0.03f).scale(wid * 0.98f, bodyH * 0.34f, 0.10f);
        bumperFrontInst.transform.set(partMat);
        batch.render(bumperFrontInst, environment);

        setColor(bumperRearInst, bumperColor);
        partMat.set(rootMat).translate(0f, bodyH * 0.25f, -len * 0.50f - 0.03f).scale(wid * 0.98f, bodyH * 0.34f, 0.10f);
        bumperRearInst.transform.set(partMat);
        batch.render(bumperRearInst, environment);

        // 4. Four Wheels
        float wx = wid * 0.48f;
        float wz = len * 0.31f;
        float[][] wPos = {{-wx, wz}, {wx, wz}, {-wx, -wz}, {wx, -wz}};
        for (int i = 0; i < 4; i++) {
            setColor(wheels[i], tireColor);
            partMat.set(rootMat).translate(wPos[i][0], 0.02f, wPos[i][1]).scale(0.16f, 0.36f, 0.38f);
            wheels[i].transform.set(partMat);
            batch.render(wheels[i], environment);
        }

        // 5. Headlights (+Z front) & Taillights (-Z rear)
        Color hlCol = car.headlightsOn ? headOnColor : headOffColor;
        Color tlCol = car.braking ? tailBrakeColor : tailDimColor;
        float lx = wid * 0.33f;
        for (int i = 0; i < 2; i++) {
            float sx = (i == 0) ? -lx : lx;
            setColor(headlights[i], hlCol);
            partMat.set(rootMat).translate(sx, bodyH * 0.62f, len * 0.50f + 0.02f).scale(0.22f, 0.12f, 0.06f);
            headlights[i].transform.set(partMat);
            batch.render(headlights[i], environment);

            setColor(taillights[i], tlCol);
            partMat.set(rootMat).translate(sx, bodyH * 0.62f, -len * 0.50f - 0.02f).scale(0.22f, 0.12f, 0.06f);
            taillights[i].transform.set(partMat);
            batch.render(taillights[i], environment);
        }
    }

    @Override
    public void dispose() {
        unitBoxModel.dispose();
    }
}
