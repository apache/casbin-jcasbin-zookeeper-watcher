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

import org.apache.zookeeper.WatchedEvent;
import org.apache.zookeeper.Watcher.Event.EventType;
import org.apache.zookeeper.ZooKeeper;

import java.util.function.Consumer;

/**
 * WatchThread monitors ZooKeeper node changes and triggers callbacks.
 */
public class WatchThread extends Thread {
    private final ZooKeeper zooKeeper;
    private final String nodePath;
    private volatile boolean running = true;
    private Runnable updateCallback;
    private Consumer<String> consumerCallback;

    public WatchThread(ZooKeeper zooKeeper, String nodePath) {
        super("ZooKeeperWatchThread");
        this.zooKeeper = zooKeeper;
        this.nodePath = nodePath;
        this.setDaemon(true);
    }

    public void setUpdateCallback(Runnable runnable) {
        this.updateCallback = runnable;
    }

    public void setUpdateCallback(Consumer<String> consumer) {
        this.consumerCallback = consumer;
    }

    @Override
    public void run() {
        while (running) {
            try {
                // Set a watch on the node
                byte[] data = zooKeeper.getData(nodePath, event -> {
                    if (event.getType() == EventType.NodeDataChanged) {
                        // Notify callbacks when data changes
                        if (updateCallback != null) {
                            updateCallback.run();
                        }
                        if (consumerCallback != null) {
                            try {
                                byte[] newData = zooKeeper.getData(nodePath, false, null);
                                String message = new String(newData);
                                consumerCallback.accept("Node: " + nodePath + " Message: " + message);
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }
                    }
                }, null);

                // Wait before checking again
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                e.printStackTrace();
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    public void stopWatch() {
        running = false;
        this.interrupt();
    }
}
