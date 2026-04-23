package com.angadi;

import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.jackson.JacksonFeature;

import com.angadi.resource.AuthResource;
import com.angadi.resource.CategoryResource;
import com.angadi.resource.ProductResource;
import com.angadi.resource.CartResource;
import com.angadi.resource.ProfileResource;
import com.angadi.resource.OrderResource;

/**
 * AppConfig.java
 * Jersey configuration class.
 *
 * Registers:
 *  - JSON support
 *  - All API resource classes
 *  - Optional package scanning
 */
public class AppConfig extends ResourceConfig {

    public AppConfig() {

        // Enable JSON support
        register(JacksonFeature.class);

        // Register all resource classes manually
        register(AuthResource.class);
        register(CategoryResource.class);
        register(ProductResource.class);
        register(CartResource.class);
        register(ProfileResource.class);
        register(OrderResource.class);

        // BONUS: Scan all resources from a package
        // (This lets you avoid manually registering each new API class)
        packages("com.angadi.resource");

        System.out.println("📌 Jersey AppConfig Loaded Successfully");
    }
}
