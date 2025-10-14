// Copyright 2025 The casbin Authors. All Rights Reserved.
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//      http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

package org.casbin.watcher;

import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.ZooDefs;
import org.apache.zookeeper.ZooKeeper;
import org.casbin.jcasbin.persist.Watcher;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * ZooKeeperWatcher is an Apache ZooKeeper watcher for jCasbin.
 * It uses ZooKeeper's watch mechanism to notify other instances when policies are updated.
 */
public class ZooKeeperWatcher implements Watcher {
    private final ZooKeeper zooKeeper;
    private final String nodePath;
    private final String localId;
    private WatchThread watchThread;

    /**
     * Creates a new ZooKeeperWatcher instance.
     *
     * @param connectString ZooKeeper connection string (e.g., "localhost:2181")
     * @param sessionTimeout Session timeout in milliseconds
     * @param nodePath ZooKeeper node path to watch (e.g., "/casbin/policy")
     * @throws Exception if connection to ZooKeeper fails
     */
    public ZooKeeperWatcher(String connectString, int sessionTimeout, String nodePath) throws Exception {
        this.localId = UUID.randomUUID().toString();
        this.nodePath = nodePath;
        this.zooKeeper = new ZooKeeper(connectString, sessionTimeout, event -> {
            // Connection event handler - could be extended if needed
        });
        
        // Wait for connection to establish
        Thread.sleep(1000);
        
        // Ensure the node exists
        ensureNodeExists();
        
        // Start watching
        startWatch();
    }

    /**
     * Ensures that the watched node exists in ZooKeeper.
     */
    private void ensureNodeExists() throws Exception {
        if (zooKeeper.exists(nodePath, false) == null) {
            // Create parent nodes if necessary
            String[] parts = nodePath.split("/");
            StringBuilder currentPath = new StringBuilder();
            for (int i = 1; i < parts.length; i++) {
                currentPath.append("/").append(parts[i]);
                if (zooKeeper.exists(currentPath.toString(), false) == null) {
                    zooKeeper.create(
                        currentPath.toString(),
                        new byte[0],
                        ZooDefs.Ids.OPEN_ACL_UNSAFE,
                        CreateMode.PERSISTENT
                    );
                }
            }
        }
    }

    @Override
    public void setUpdateCallback(Runnable runnable) {
        if (watchThread != null) {
            watchThread.setUpdateCallback(runnable);
        }
    }

    @Override
    public void setUpdateCallback(Consumer<String> consumer) {
        if (watchThread != null) {
            watchThread.setUpdateCallback(consumer);
        }
    }

    @Override
    public void update() {
        try {
            // Update the node data to trigger watches
            String message = "Casbin policy has a new version from ZooKeeper watcher: " + localId;
            zooKeeper.setData(nodePath, message.getBytes(), -1);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Starts the watch thread to monitor ZooKeeper node changes.
     */
    private void startWatch() {
        watchThread = new WatchThread(zooKeeper, nodePath);
        watchThread.start();
    }

    /**
     * Closes the ZooKeeper connection and stops watching.
     */
    public void close() {
        try {
            if (watchThread != null) {
                watchThread.stopWatch();
            }
            if (zooKeeper != null) {
                zooKeeper.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
